package com.travelassistant.knowledge;

import java.time.Instant;

/**
 * A document as the administrator sees it (contract DocumentSummary). It carries the metadata and
 * never the text or the vectors.
 *
 * @param documentId the document id
 * @param title the title
 * @param author the author, or null
 * @param sourceType the source type, or null
 * @param loadedAt when it was loaded or last replaced
 */
public record DocumentSummary(
    String documentId, String title, String author, String sourceType, Instant loadedAt) {

  /**
   * Builds the summary of a stored document.
   *
   * @param document the stored document
   * @return the summary
   */
  public static DocumentSummary of(KnowledgeDocument document) {
    return new DocumentSummary(
        document.documentId().toString(),
        document.title(),
        document.author(),
        document.sourceType(),
        document.loadedAt());
  }
}
