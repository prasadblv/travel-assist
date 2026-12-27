package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingCollections;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Startup check of the knowledge collection (BR4.9, change request 2 CR2.2). It creates the
 * collection when it is absent, and refuses to start when the stored collection holds another
 * dimension than the configured embedding model, or when Qdrant cannot be reached. Failing loudly
 * here is deliberate: a knowledge base that cannot be searched should not be reported as running.
 */
@Component
public class KnowledgeStartupCheck implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(KnowledgeStartupCheck.class);

  private final KnowledgeVectorStore vectors;
  private final KnowledgeCollection collection;
  private final KnowledgeProperties properties;

  /**
   * Creates the check.
   *
   * @param vectors the vector index
   * @param collection the collection name and dimension
   * @param properties the knowledge settings (the check can be switched off for tests)
   */
  public KnowledgeStartupCheck(
      KnowledgeVectorStore vectors,
      KnowledgeCollection collection,
      KnowledgeProperties properties) {
    this.vectors = vectors;
    this.collection = collection;
    this.properties = properties;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!properties.startupCheck()) {
      LOG.info("knowledge startup check is off");
      return;
    }
    Optional<Integer> stored = storedDimension();
    if (stored.isEmpty()) {
      createCollection();
      return;
    }
    EmbeddingCollections.requireStoredDimension(
        collection.name(), stored.get(), collection.dimensions());
    LOG.info("knowledge collection checked: dimensions={}", collection.dimensions());
  }

  private Optional<Integer> storedDimension() {
    try {
      return vectors.storedDimension(collection.name());
    } catch (VectorStoreException unreachable) {
      throw new IllegalStateException(
          "Qdrant could not be reached at app.knowledge.qdrant.url; the application will not start.",
          unreachable);
    }
  }

  private void createCollection() {
    try {
      vectors.createCollection(collection.name(), collection.dimensions());
    } catch (VectorStoreException refused) {
      throw new IllegalStateException(
          "The knowledge collection could not be created in Qdrant; the application will not start.",
          refused);
    }
    LOG.info("knowledge collection created: dimensions={}", collection.dimensions());
  }
}
