package com.travelassistant.knowledge;

import java.util.List;

/**
 * Internal retrieval for Planning (contract C7, ADR-003, FR2.2). It is not an endpoint and has no
 * role check: the knowledge base is shared, and Planning has already checked the caller. Retrieval
 * embeds its text as a {@code QUERY} (BR4.6).
 */
public interface KnowledgeRetrieval {

  /**
   * Finds the knowledge that matches a plan request.
   *
   * @param query the request text
   * @param destination the destination, or null when the request has none
   * @return the current matches, highest score first; empty when nothing matches (AC2.2.2)
   * @throws com.travelassistant.shared.ApiException 400 when the query is blank; 503 when the
   *     embedding service or the index fails
   */
  List<KnowledgeMatch> retrieveForPlan(String query, String destination);
}
