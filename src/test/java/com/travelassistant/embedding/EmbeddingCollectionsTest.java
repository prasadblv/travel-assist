package com.travelassistant.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Collection names carry the provider, model, and dimension, and a stored dimension that differs
 * from the configured one refuses startup (change request 2, Part A: the dimension rule).
 */
class EmbeddingCollectionsTest {

  @Test
  void theNameCarriesTheProviderTheModelAndTheDimension() {
    assertThat(
            EmbeddingCollections.collectionName(
                "knowledge_custom", EmbeddingProvider.OPENAI, "text-embedding-3-small", 1536))
        .isEqualTo("knowledge_custom__openai__text_embedding_3_small__1536");
  }

  @Test
  void aSwitchOfProviderPicksADifferentCollection() {
    String openAi =
        EmbeddingCollections.collectionName(
            "knowledge_custom", EmbeddingProvider.OPENAI, "text-embedding-3-small", 1536);
    String voyage =
        EmbeddingCollections.collectionName(
            "knowledge_custom", EmbeddingProvider.VOYAGE, "voyage-4", 1024);

    assertThat(voyage).isNotEqualTo(openAi).contains("voyage", "voyage_4", "1024");
  }

  @Test
  void aMatchingStoredDimensionStartsCleanly() {
    EmbeddingCollections.requireStoredDimension("knowledge_custom__x", 1024, 1024);
  }

  @Test
  void aMismatchedStoredDimensionRefusesWithTheRebuildRule() {
    assertThatThrownBy(
            () -> EmbeddingCollections.requireStoredDimension("knowledge_custom__x", 1536, 1024))
        .isInstanceOfSatisfying(
            EmbeddingException.class,
            failure -> {
              assertThat(failure.code()).isEqualTo(EmbeddingErrorCode.EMBEDDING_DIMENSION_MISMATCH);
              assertThat(failure.getMessage()).contains("1536", "1024", "Rebuild the collection");
            });
  }
}
