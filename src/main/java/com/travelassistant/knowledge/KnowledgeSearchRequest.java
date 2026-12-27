package com.travelassistant.knowledge;

/**
 * The administrator test query (contract KnowledgeSearchRequest).
 *
 * @param query the text to search for
 * @param topK how many matches to return, 1 to 20; default 5 when absent (BR4.13)
 */
public record KnowledgeSearchRequest(String query, Integer topK) {}
