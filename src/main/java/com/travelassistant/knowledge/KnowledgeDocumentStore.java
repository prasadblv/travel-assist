package com.travelassistant.knowledge;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The document catalogue (table {@code knowledge_document}, owner U4). The services depend on this
 * interface; {@link JdbcKnowledgeDocumentStore} is the PostgreSQL adapter.
 */
public interface KnowledgeDocumentStore {

  /**
   * Adds a document.
   *
   * @param document the document
   */
  void insert(KnowledgeDocument document);

  /**
   * Reads a document and locks its row until the surrounding transaction ends. Replace and delete
   * use it so that two changes to one document run one after the other (BR4.12).
   *
   * @param documentId the document id
   * @return the document, or empty when none has that id
   */
  Optional<KnowledgeDocument> lockById(UUID documentId);

  /**
   * Records a new revision of a document.
   *
   * @param document the document with its new revision, time, and administrator
   */
  void updateRevision(KnowledgeDocument document);

  /**
   * Removes a document.
   *
   * @param documentId the document id
   */
  void delete(UUID documentId);

  /**
   * Returns one page, newest first.
   *
   * @param after the position after which to start, or null for the first page
   * @param limit the page size; one more row is read to know whether a next page exists
   * @return up to {@code limit + 1} documents, newest first
   */
  List<KnowledgeDocument> page(DocumentPosition after, int limit);

  /**
   * Returns the current revision and title of each listed document.
   *
   * @param documentIds the ids to look up
   * @return the heads by document id; a missing id has no entry
   */
  Map<String, DocumentHead> currentHeads(Collection<String> documentIds);

  /**
   * The current title and revision of a document, for matching chunks (BR4.11).
   *
   * @param title the title
   * @param revisionId the current revision
   */
  record DocumentHead(String title, String revisionId) {}

  /**
   * A position in the newest-first order: the loaded time and document id of the last row read.
   *
   * @param loadedAt the loaded time of the last row
   * @param documentId the id of the last row
   */
  record DocumentPosition(Instant loadedAt, UUID documentId) {}
}
