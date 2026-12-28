package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingClient;
import com.travelassistant.embedding.EmbeddingException;
import com.travelassistant.embedding.EmbeddingInputType;
import com.travelassistant.embedding.EmbeddingProvider;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * In-memory stand-ins for the three boundaries of the knowledge base: the embedding client, the
 * vector index, and the document catalogue. Each one can be switched to fail, so the tests can
 * prove what a failure leaves behind. The scoring is deliberately simple (a dot product), so that
 * the order of results is known in advance.
 */
final class KnowledgeFakes {

  private KnowledgeFakes() {}

  /**
   * Embeds a text as [mentions Paris, mentions bread, 0.1]; records the input type of each call.
   */
  static final class FakeEmbeddingClient implements EmbeddingClient {

    static final int DIMENSIONS = 3;

    final List<EmbeddingInputType> inputTypes = new ArrayList<>();
    final List<String> texts = new ArrayList<>();
    EmbeddingException failure;

    @Override
    public List<float[]> embed(List<String> inputs, EmbeddingInputType inputType) {
      if (failure != null) {
        throw failure;
      }
      inputTypes.add(inputType);
      texts.addAll(inputs);
      return inputs.stream().map(FakeEmbeddingClient::vectorOf).toList();
    }

    static float[] vectorOf(String text) {
      String lower = text.toLowerCase(java.util.Locale.ROOT);
      return new float[] {
        lower.contains("paris") ? 1f : 0f, lower.contains("bread") ? 1f : 0f, 0.1f
      };
    }

    @Override
    public EmbeddingProvider provider() {
      return EmbeddingProvider.OPENAI;
    }

    @Override
    public String model() {
      return "fake-model";
    }

    @Override
    public int dimensions() {
      return DIMENSIONS;
    }
  }

  /** A vector index in memory: a list of points and a dot-product search. */
  static final class InMemoryVectorStore implements KnowledgeVectorStore {

    final Map<String, Integer> collections = new HashMap<>();
    final List<ChunkVector> points = new ArrayList<>();
    int lastLimit = -1;
    boolean failUpsert;
    boolean failSearch;
    boolean failAll;

    private void check(boolean failing) {
      if (failAll || failing) {
        throw new VectorStoreException("fake index is down");
      }
    }

    @Override
    public Optional<Integer> storedDimension(String collection) {
      check(false);
      return Optional.ofNullable(collections.get(collection));
    }

    @Override
    public void createCollection(String collection, int dimensions) {
      check(false);
      collections.put(collection, dimensions);
    }

    @Override
    public void upsert(String collection, List<ChunkVector> chunks) {
      check(failUpsert);
      points.addAll(chunks);
    }

    @Override
    public List<VectorHit> search(String collection, float[] query, int limit) {
      check(failSearch);
      lastLimit = limit;
      return points.stream()
          .map(
              point ->
                  new VectorHit(
                      point.documentId(),
                      point.revisionId(),
                      point.text(),
                      dot(point.vector(), query)))
          .sorted(Comparator.comparingDouble((VectorHit hit) -> hit.score()).reversed())
          .limit(limit)
          .toList();
    }

    @Override
    public void deleteDocument(String collection, String documentId) {
      check(false);
      points.removeIf(point -> point.documentId().equals(documentId));
    }

    @Override
    public void deleteOtherRevisions(String collection, String documentId, String keptRevisionId) {
      check(false);
      points.removeIf(
          point ->
              point.documentId().equals(documentId) && !point.revisionId().equals(keptRevisionId));
    }

    @Override
    public void deleteRevision(String collection, String documentId, String revisionId) {
      check(false);
      points.removeIf(
          point -> point.documentId().equals(documentId) && point.revisionId().equals(revisionId));
    }

    int pointsOf(String documentId) {
      return (int) points.stream().filter(p -> p.documentId().equals(documentId)).count();
    }

    private static float dot(float[] a, float[] b) {
      float sum = 0f;
      for (int i = 0; i < a.length; i++) {
        sum += a[i] * b[i];
      }
      return sum;
    }
  }

  /** A document catalogue in memory, ordered newest first like the PostgreSQL adapter. */
  static final class InMemoryDocumentStore implements KnowledgeDocumentStore {

    final Map<UUID, KnowledgeDocument> rows = new LinkedHashMap<>();
    boolean failInsert;
    Runnable beforeLock;

    @Override
    public void insert(KnowledgeDocument document) {
      if (failInsert) {
        throw new DataAccessResourceFailureException("database dropped");
      }
      rows.put(document.documentId(), document);
    }

    @Override
    public Optional<KnowledgeDocument> lockById(UUID documentId) {
      if (beforeLock != null) {
        Runnable action = beforeLock;
        beforeLock = null;
        action.run();
      }
      return Optional.ofNullable(rows.get(documentId));
    }

    @Override
    public void updateRevision(KnowledgeDocument document) {
      rows.put(document.documentId(), document);
    }

    @Override
    public void delete(UUID documentId) {
      rows.remove(documentId);
    }

    @Override
    public List<KnowledgeDocument> page(DocumentPosition after, int limit) {
      return rows.values().stream()
          .sorted(
              Comparator.comparing(KnowledgeDocument::loadedAt)
                  .thenComparing(KnowledgeDocument::documentId)
                  .reversed())
          .filter(
              doc ->
                  after == null
                      || Comparator.comparing(KnowledgeDocument::loadedAt)
                              .thenComparing(KnowledgeDocument::documentId)
                              .compare(doc, asRow(after))
                          < 0)
          .limit(limit + 1L)
          .toList();
    }

    @Override
    public Map<String, DocumentHead> currentHeads(Collection<String> documentIds) {
      Map<String, DocumentHead> heads = new HashMap<>();
      for (KnowledgeDocument doc : rows.values()) {
        if (documentIds.contains(doc.documentId().toString())) {
          heads.put(
              doc.documentId().toString(),
              new DocumentHead(doc.title(), doc.revisionId().toString()));
        }
      }
      return heads;
    }

    private static KnowledgeDocument asRow(DocumentPosition position) {
      return new KnowledgeDocument(
          position.documentId(), "", null, null, null, position.loadedAt(), null, 1, "");
    }
  }
}
