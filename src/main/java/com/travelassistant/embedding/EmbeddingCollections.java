package com.travelassistant.embedding;

import java.util.Locale;

/**
 * Keeps vector collections in step with the embedding provider (change request 2, Part A).
 *
 * <p>Switching provider or model changes the vector space, so vectors from one cannot be searched
 * with another. The rule: a collection's name carries the provider, the model, and the dimension
 * (so a switch picks a new collection), and {@link #requireStoredDimension} refuses to start when a
 * collection under the name holds another dimension. The rebuild rule is in code-summary.md and
 * infrastructure-specification.md. U1 has no collection; U4 calls these at startup.
 */
public final class EmbeddingCollections {

  private EmbeddingCollections() {}

  /**
   * Builds the collection name for a configured provider, model, and dimension.
   *
   * @param base the base collection name from configuration, for example {@code knowledge_custom}
   * @param provider the embedding provider
   * @param model the model name
   * @param dimensions the vector dimension
   * @return for example {@code knowledge_custom__openai__text_embedding_3_small__1536}
   */
  public static String collectionName(
      String base, EmbeddingProvider provider, String model, int dimensions) {
    return base + "__" + provider.setting() + "__" + slug(model) + "__" + dimensions;
  }

  /**
   * Refuses to start when a collection holds vectors of another dimension than configured.
   *
   * @param collection the collection name
   * @param storedDimension the dimension the collection was built with
   * @param configuredDimension the dimension configured for the embedding provider
   * @throws EmbeddingException with EMBEDDING_DIMENSION_MISMATCH when the two differ
   */
  public static void requireStoredDimension(
      String collection, int storedDimension, int configuredDimension) {
    if (storedDimension != configuredDimension) {
      throw new EmbeddingException(
          EmbeddingErrorCode.EMBEDDING_DIMENSION_MISMATCH,
          "Collection '"
              + collection
              + "' holds vectors of "
              + storedDimension
              + " values, but the configured embedding dimension is "
              + configuredDimension
              + ". Rebuild the collection with the configured provider and model before use. "
              + "The application will not start.");
    }
  }

  private static String slug(String model) {
    String lower = model.toLowerCase(Locale.ROOT);
    return lower.replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
  }
}
