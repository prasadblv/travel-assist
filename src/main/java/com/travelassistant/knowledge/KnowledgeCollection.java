package com.travelassistant.knowledge;

/**
 * The one vector collection of the knowledge base.
 *
 * @param name the physical name, carrying provider, model and dimension (BR1.17)
 * @param dimensions the vector size every point must have
 */
public record KnowledgeCollection(String name, int dimensions) {}
