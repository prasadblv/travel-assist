package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingClientFactory;
import com.travelassistant.embedding.EmbeddingCollections;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the knowledge settings and the one collection the knowledge base uses (BR1.17, BR4.9). */
@Configuration
@EnableConfigurationProperties(KnowledgeProperties.class)
public class KnowledgeConfiguration {

  /**
   * Names the collection from the chosen embedding provider, model and dimension (change request
   * 2). A switch of provider or model picks another collection, so vectors of two vector spaces
   * never mix.
   *
   * @param properties the knowledge settings
   * @param embeddings the embedding factory, which holds the chosen provider and its settings
   * @return the collection name and dimension
   */
  @Bean
  KnowledgeCollection knowledgeCollection(
      KnowledgeProperties properties, EmbeddingClientFactory embeddings) {
    var settings = embeddings.settings();
    int dimensions = settings.dimensions();
    String name =
        EmbeddingCollections.collectionName(
            properties.collectionBase(), embeddings.provider(), settings.model(), dimensions);
    return new KnowledgeCollection(name, dimensions);
  }
}
