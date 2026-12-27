package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingInputType;
import com.travelassistant.identity.AdministratorCheck;
import com.travelassistant.identity.Caller;
import com.travelassistant.knowledge.KnowledgeDocumentStore.DocumentHead;
import com.travelassistant.knowledge.KnowledgeVectorStore.VectorHit;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Retrieval over the knowledge base: the administrator test (US4.2, FR3.3) and the internal
 * retrieval for plans (US2.2, C7). Every query is embedded as a {@code QUERY} (BR4.6). Only matches
 * whose revision is the document's current one are returned (BR4.11), and only the start of each
 * chunk is returned as its excerpt (BR4.15).
 */
@Service
public class KnowledgeRetrievalService implements KnowledgeRetrieval {

  /** The longest query accepted, in characters (BR4.13). */
  static final int MAX_QUERY = 1000;

  private final KnowledgeVectorStore vectors;
  private final KnowledgeDocumentStore store;
  private final KnowledgeEmbedder embedder;
  private final KnowledgeCollection collection;
  private final KnowledgeProperties properties;
  private final KnowledgeMetrics metrics;
  private final AdministratorCheck administratorCheck;

  /**
   * Creates the service.
   *
   * @param vectors the vector index
   * @param store the document catalogue
   * @param embedder the embedding caller
   * @param collection the collection name
   * @param properties the knowledge settings
   * @param metrics the metrics
   * @param administratorCheck the role check (C6)
   */
  public KnowledgeRetrievalService(
      KnowledgeVectorStore vectors,
      KnowledgeDocumentStore store,
      KnowledgeEmbedder embedder,
      KnowledgeCollection collection,
      KnowledgeProperties properties,
      KnowledgeMetrics metrics,
      AdministratorCheck administratorCheck) {
    this.vectors = vectors;
    this.store = store;
    this.embedder = embedder;
    this.collection = collection;
    this.properties = properties;
    this.metrics = metrics;
    this.administratorCheck = administratorCheck;
  }

  /**
   * The administrator test query (AC4.2.1, AC4.2.2).
   *
   * @param caller the signed-in caller; must be an Administrator
   * @param request the query and the optional top k
   * @return the matches, highest score first
   * @throws com.travelassistant.shared.ApiException 403 ROLE_REQUIRED; 400 for the query or top k;
   *     503 when the embedding service or the index fails
   */
  public KnowledgeSearchResponse search(Caller caller, KnowledgeSearchRequest request) {
    administratorCheck.requireAdministrator(caller);
    int topK = request.topK() == null ? properties.defaultTopK() : request.topK();
    if (topK < 1 || topK > properties.maxTopK()) {
      throw KnowledgeErrors.topKOutOfRange(properties.maxTopK());
    }
    return new KnowledgeSearchResponse(run(checkedQuery(request.query()), topK));
  }

  @Override
  public List<KnowledgeMatch> retrieveForPlan(String query, String destination) {
    String checked = checkedQuery(query);
    String text =
        destination == null || destination.isBlank()
            ? checked
            : destination.strip() + ": " + checked;
    return run(text, properties.planTopK());
  }

  private List<KnowledgeMatch> run(String query, int limit) {
    long started = System.nanoTime();
    float[] queryVector = embedder.embed(List.of(query), EmbeddingInputType.QUERY).get(0);
    List<VectorHit> hits;
    try {
      hits = vectors.search(collection.name(), queryVector, limit);
    } catch (VectorStoreException failure) {
      throw KnowledgeErrors.vectorStoreUnavailable();
    }
    List<KnowledgeMatch> matches = currentMatches(hits);
    metrics.recordSearch(!matches.isEmpty());
    metrics.recordSearchDuration(Duration.ofNanos(System.nanoTime() - started));
    return matches;
  }

  /**
   * Keeps the hits whose document exists and whose revision is current, and attaches the current
   * title. Stale vectors and vectors of deleted documents drop out here (BR4.11).
   */
  private List<KnowledgeMatch> currentMatches(List<VectorHit> hits) {
    List<String> documentIds = hits.stream().map(VectorHit::documentId).distinct().toList();
    Map<String, DocumentHead> heads = store.currentHeads(documentIds);
    return hits.stream()
        .filter(hit -> isCurrent(hit, heads.get(hit.documentId())))
        .sorted(Comparator.comparingDouble((VectorHit hit) -> hit.score()).reversed())
        .map(
            hit ->
                new KnowledgeMatch(
                    hit.documentId(),
                    heads.get(hit.documentId()).title(),
                    excerpt(hit.text()),
                    hit.score()))
        .toList();
  }

  private static boolean isCurrent(VectorHit hit, DocumentHead head) {
    return head != null && head.revisionId().equals(hit.revisionId());
  }

  private String excerpt(String text) {
    String stripped = text.strip();
    int limit = properties.excerptCharacters();
    return stripped.length() <= limit ? stripped : stripped.substring(0, limit);
  }

  private static String checkedQuery(String query) {
    if (query == null || query.isBlank()) {
      throw KnowledgeErrors.validation("query", "Enter a query.");
    }
    String stripped = query.strip();
    if (stripped.length() > MAX_QUERY) {
      throw KnowledgeErrors.validation(
          "query", "The query is longer than " + MAX_QUERY + " characters.");
    }
    return stripped;
  }
}
