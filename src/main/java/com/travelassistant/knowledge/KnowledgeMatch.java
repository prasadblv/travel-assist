package com.travelassistant.knowledge;

/**
 * One match of a retrieval (contract KnowledgeSearchResponse, and the C7 result for Planning). A
 * match is one chunk; a document can appear more than once.
 *
 * @param documentId the document of the chunk
 * @param title the document's current title
 * @param excerpt the start of the chunk text (BR4.15)
 * @param score the similarity score, highest first
 */
public record KnowledgeMatch(String documentId, String title, String excerpt, float score) {}
