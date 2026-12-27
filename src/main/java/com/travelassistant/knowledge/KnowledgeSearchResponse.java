package com.travelassistant.knowledge;

import java.util.List;

/**
 * The matches of an administrator test query, highest score first (contract
 * KnowledgeSearchResponse).
 *
 * @param matches the matches; empty when the knowledge base has nothing current to return
 */
public record KnowledgeSearchResponse(List<KnowledgeMatch> matches) {}
