package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingInputType;
import com.travelassistant.identity.AdministratorCheck;
import com.travelassistant.identity.Caller;
import com.travelassistant.knowledge.KnowledgeDocumentStore.DocumentPosition;
import com.travelassistant.knowledge.KnowledgeVectorStore.ChunkVector;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Administrator operations on the knowledge base (US4.1, US4.3; FR3.1, FR3.4). Every operation
 * checks the Administrator role first (BR4.1, contract C6). Vectors are written before the
 * catalogue row, so a refused or failed change leaves no visible document (BR4.8, BR4.11, BR4.16).
 */
@Service
public class DocumentService {

  private static final Logger LOG = LoggerFactory.getLogger(DocumentService.class);

  /** Default page size and its maximum for the document list (contract Limit parameter). */
  static final int DEFAULT_PAGE = 20;

  static final int MAX_PAGE = 100;

  private static final int MAX_TITLE = 200;
  private static final int MAX_AUTHOR = 200;
  private static final int MAX_SOURCE_TYPE = 64;

  private final KnowledgeDocumentStore store;
  private final KnowledgeVectorStore vectors;
  private final KnowledgeEmbedder embedder;
  private final KnowledgeCollection collection;
  private final KnowledgeProperties properties;
  private final AdministratorCheck administratorCheck;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the document catalogue
   * @param vectors the vector index
   * @param embedder the embedding caller
   * @param collection the collection name and dimension
   * @param properties the knowledge settings
   * @param administratorCheck the role check (C6)
   * @param transactions transaction support for the row lock
   * @param clock source of time
   */
  public DocumentService(
      KnowledgeDocumentStore store,
      KnowledgeVectorStore vectors,
      KnowledgeEmbedder embedder,
      KnowledgeCollection collection,
      KnowledgeProperties properties,
      AdministratorCheck administratorCheck,
      TransactionTemplate transactions,
      Clock clock) {
    this.store = store;
    this.vectors = vectors;
    this.embedder = embedder;
    this.collection = collection;
    this.properties = properties;
    this.administratorCheck = administratorCheck;
    this.transactions = transactions;
    this.clock = clock;
  }

  /**
   * Loads a new document (FR3.1, AC4.1.1, AC4.1.3).
   *
   * @param caller the signed-in caller; must be an Administrator
   * @param file the document file
   * @param title the title
   * @param author the author, optional
   * @param sourceType the source type, optional
   * @return the stored document's summary
   * @throws com.travelassistant.shared.ApiException 403 ROLE_REQUIRED; 400 for a field or file; 503
   *     EMBEDDING_UNAVAILABLE or VECTOR_STORE_UNAVAILABLE (nothing saved)
   */
  public DocumentSummary load(
      Caller caller, MultipartFile file, String title, String author, String sourceType) {
    administratorCheck.requireAdministrator(caller);
    Metadata metadata = Metadata.of(title, author, sourceType);
    List<String> chunks = chunksOf(file);
    UUID documentId = UUID.randomUUID();
    UUID revision = UUID.randomUUID();
    List<float[]> vectorsOfChunks = embedder.embed(chunks, EmbeddingInputType.DOCUMENT);
    try {
      writeChunks(documentId, revision, chunks, vectorsOfChunks);
    } catch (RuntimeException failure) {
      discardQuietly(documentId, null);
      throw failure;
    }
    KnowledgeDocument document =
        new KnowledgeDocument(
            documentId,
            metadata.title(),
            metadata.author(),
            metadata.sourceType(),
            caller.userId(),
            clock.instant(),
            revision,
            chunks.size(),
            collection.name());
    try {
      store.insert(document);
    } catch (RuntimeException failure) {
      discardQuietly(documentId, null);
      throw failure;
    }
    LOG.info("document loaded: documentId={} chunks={}", documentId, chunks.size());
    return DocumentSummary.of(document);
  }

  /**
   * Replaces a document's content and metadata (FR3.4, AC4.3.1). The id stays the same; retrieval
   * shows the new content once the replace is saved.
   *
   * @param caller the signed-in caller; must be an Administrator
   * @param documentIdText the document id from the path
   * @param file the new file
   * @param title the title
   * @param author the author, optional
   * @param sourceType the source type, optional
   * @return the document's summary after the replace
   * @throws com.travelassistant.shared.ApiException 403, 400, 404 NOT_FOUND, or 503 (nothing
   *     changed)
   */
  public DocumentSummary replace(
      Caller caller,
      String documentIdText,
      MultipartFile file,
      String title,
      String author,
      String sourceType) {
    administratorCheck.requireAdministrator(caller);
    Metadata metadata = Metadata.of(title, author, sourceType);
    List<String> chunks = chunksOf(file);
    UUID documentId = parseId(documentIdText);
    UUID revision = UUID.randomUUID();
    KnowledgeDocument next =
        new KnowledgeDocument(
            documentId,
            metadata.title(),
            metadata.author(),
            metadata.sourceType(),
            caller.userId(),
            clock.instant(),
            revision,
            chunks.size(),
            collection.name());
    // Non-locking existence check first so an unknown id is refused before embedding (BR4.12)
    // without holding a pooled DB connection or row lock across slow provider calls (R-01).
    KnowledgeDocumentStore.DocumentHead head =
        store.currentHeads(List.of(documentId.toString())).get(documentId.toString());
    if (head == null) {
      throw KnowledgeErrors.notFound();
    }
    UUID expectedRevision = UUID.fromString(head.revisionId());
    List<float[]> embedded = embedder.embed(chunks, EmbeddingInputType.DOCUMENT);
    try {
      writeChunks(documentId, revision, chunks, embedded);
    } catch (RuntimeException failure) {
      discardRevisionQuietly(documentId, revision);
      throw failure;
    }
    UUID previousRevision;
    try {
      previousRevision =
          transactions.execute(
              status -> {
                KnowledgeDocument current =
                    store.lockById(documentId).orElseThrow(KnowledgeErrors::notFound);
                if (!current.revisionId().equals(expectedRevision)) {
                  throw KnowledgeErrors.concurrentUpdate();
                }
                store.updateRevision(next);
                return current.revisionId();
              });
    } catch (RuntimeException failure) {
      // Remove only this attempt's staged revision; never delete a concurrent winner's revision.
      discardRevisionQuietly(documentId, revision);
      throw failure;
    }
    removeRevisionQuietly(documentId, revision, previousRevision);
    LOG.info("document replaced: documentId={} chunks={}", documentId, chunks.size());
    return DocumentSummary.of(next);
  }

  /**
   * Deletes a document (FR3.4, AC4.3.2). Its vectors go first, so it stops appearing in retrieval
   * before its row is removed.
   *
   * @param caller the signed-in caller; must be an Administrator
   * @param documentIdText the document id from the path
   * @throws com.travelassistant.shared.ApiException 403, 404 NOT_FOUND, or 503 (nothing removed)
   */
  public void delete(Caller caller, String documentIdText) {
    administratorCheck.requireAdministrator(caller);
    UUID documentId = parseId(documentIdText);
    transactions.executeWithoutResult(
        status -> {
          KnowledgeDocument current =
              store.lockById(documentId).orElseThrow(KnowledgeErrors::notFound);
          try {
            vectors.deleteDocument(current.collectionName(), documentId.toString());
          } catch (VectorStoreException failure) {
            throw KnowledgeErrors.vectorStoreUnavailable();
          }
          store.delete(documentId);
        });
    LOG.info("document deleted: documentId={}", documentId);
  }

  /**
   * Lists documents, newest first, one page at a time (contract GET /kb/documents).
   *
   * @param caller the signed-in caller; must be an Administrator
   * @param limit the page size, 1 to 100, default 20
   * @param cursor the cursor of the page to read, or null for the first page
   * @return the page
   * @throws com.travelassistant.shared.ApiException 403, 400 for limit or cursor
   */
  public DocumentPage list(Caller caller, Integer limit, String cursor) {
    administratorCheck.requireAdministrator(caller);
    int size = limit == null ? DEFAULT_PAGE : limit;
    if (size < 1 || size > MAX_PAGE) {
      throw KnowledgeErrors.validation("limit", "Limit must be from 1 to " + MAX_PAGE + ".");
    }
    DocumentPosition after =
        cursor == null || cursor.isBlank() ? null : DocumentCursor.decode(cursor);
    List<KnowledgeDocument> rows = store.page(after, size);
    boolean more = rows.size() > size;
    List<KnowledgeDocument> shown = more ? rows.subList(0, size) : rows;
    String next = null;
    if (more) {
      KnowledgeDocument last = shown.get(shown.size() - 1);
      next = DocumentCursor.encode(new DocumentPosition(last.loadedAt(), last.documentId()));
    }
    return new DocumentPage(shown.stream().map(DocumentSummary::of).toList(), next);
  }

  private List<String> chunksOf(MultipartFile file) {
    String text = DocumentReader.read(file, properties.maxUploadBytes());
    List<String> chunks =
        TextChunker.chunk(text, properties.chunkSize(), properties.chunkOverlap());
    if (chunks.isEmpty()) {
      throw KnowledgeErrors.validation("file", "The file has no text in it.");
    }
    return chunks;
  }

  /**
   * Writes the chunk vectors of one revision. A failure is refused as unavailable; the caller
   * decides what to remove, because a replace keeps the previous revision and a load keeps nothing.
   */
  private void writeChunks(
      UUID documentId, UUID revision, List<String> chunks, List<float[]> embedded) {
    List<ChunkVector> rows = new ArrayList<>(chunks.size());
    for (int i = 0; i < chunks.size(); i++) {
      rows.add(
          new ChunkVector(
              documentId.toString(), revision.toString(), i, chunks.get(i), embedded.get(i)));
    }
    try {
      vectors.upsert(collection.name(), rows);
    } catch (VectorStoreException failure) {
      throw KnowledgeErrors.vectorStoreUnavailable();
    }
  }

  /**
   * Removes the vectors of a document that are not the kept revision. With no kept revision it
   * removes all of them. A failure here is logged, not raised: the stale vectors stay invisible to
   * retrieval (BR4.11).
   */
  private void discardQuietly(UUID documentId, UUID keptRevision) {
    try {
      if (keptRevision == null) {
        vectors.deleteDocument(collection.name(), documentId.toString());
      } else {
        vectors.deleteOtherRevisions(
            collection.name(), documentId.toString(), keptRevision.toString());
      }
    } catch (VectorStoreException failure) {
      LOG.warn("could not remove unsaved vectors: documentId={}", documentId);
    }
  }

  /** Removes only the vectors of one staged revision; other revisions are never touched. */
  private void discardRevisionQuietly(UUID documentId, UUID stagedRevision) {
    try {
      vectors.deleteRevision(collection.name(), documentId.toString(), stagedRevision.toString());
    } catch (VectorStoreException failure) {
      LOG.warn("could not remove staged vectors: documentId={}", documentId);
    }
  }

  /** After a committed replace, removes only the superseded revision (never a newer revision). */
  private void removeRevisionQuietly(UUID documentId, UUID revision, UUID previousRevision) {
    try {
      vectors.deleteRevision(collection.name(), documentId.toString(), previousRevision.toString());
    } catch (VectorStoreException failure) {
      LOG.warn(
          "previous vectors not yet removed: documentId={} previousRevision={}",
          documentId,
          previousRevision);
    }
  }

  private static UUID parseId(String text) {
    try {
      return UUID.fromString(text);
    } catch (IllegalArgumentException notAnId) {
      throw KnowledgeErrors.notFound();
    }
  }

  /** The metadata of a document after its checks (BR4.5). */
  record Metadata(String title, String author, String sourceType) {

    static Metadata of(String title, String author, String sourceType) {
      String checkedTitle = title == null ? "" : title.strip();
      if (checkedTitle.isEmpty() || checkedTitle.length() > MAX_TITLE) {
        throw KnowledgeErrors.validation(
            "title", "Give the document a title of 1 to " + MAX_TITLE + " characters.");
      }
      String checkedAuthor = blankToNull(author);
      if (checkedAuthor != null && checkedAuthor.length() > MAX_AUTHOR) {
        throw KnowledgeErrors.validation(
            "author", "The author is longer than " + MAX_AUTHOR + " characters.");
      }
      String checkedSource = blankToNull(sourceType);
      if (checkedSource != null && checkedSource.length() > MAX_SOURCE_TYPE) {
        throw KnowledgeErrors.validation(
            "sourceType", "The source type is longer than " + MAX_SOURCE_TYPE + " characters.");
      }
      return new Metadata(checkedTitle, checkedAuthor, checkedSource);
    }

    private static String blankToNull(String value) {
      if (value == null || value.isBlank()) {
        return null;
      }
      return value.strip();
    }
  }
}
