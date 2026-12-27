package com.travelassistant.knowledge;

import java.time.Instant;
import java.util.UUID;

/**
 * A stored knowledge document: its metadata and the revision of its vectors (entities.md, U4).
 *
 * @param documentId the document id
 * @param title the title, required (BR4.5)
 * @param author the author, or null
 * @param sourceType the source type, or null
 * @param loadedByUserId the administrator who loaded or last replaced it
 * @param loadedAt when it was loaded or last replaced
 * @param revisionId the revision whose vectors are current (BR4.8)
 * @param chunkCount the chunks in the current revision
 * @param collectionName the collection holding the vectors
 */
public record KnowledgeDocument(
    UUID documentId,
    String title,
    String author,
    String sourceType,
    UUID loadedByUserId,
    Instant loadedAt,
    UUID revisionId,
    int chunkCount,
    String collectionName) {}
