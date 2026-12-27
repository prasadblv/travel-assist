package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** The knowledge settings: an unusable combination refuses to start (BR4.7, BR4.13, BR4.14). */
class KnowledgePropertiesTest {

  private static final KnowledgeProperties.Qdrant QDRANT =
      new KnowledgeProperties.Qdrant("http://qdrant:6333", "", Duration.ofSeconds(5));

  @Test
  void theStatedDefaultsAreAccepted() {
    KnowledgeProperties properties = build(1000, 150, 5, 20, 5, 300);

    assertThat(properties.chunkSize()).isEqualTo(1000);
    assertThat(properties.chunkOverlap()).isEqualTo(150);
    assertThat(properties.maxUploadBytes()).isEqualTo(1_048_576L);
  }

  @Test
  void anOverlapNotBelowTheChunkSizeIsRefused() {
    assertThatThrownBy(() -> build(100, 100, 5, 20, 5, 300))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("chunk-overlap");
  }

  @Test
  void aDefaultTopKAboveTheMaximumIsRefused() {
    assertThatThrownBy(() -> build(1000, 150, 25, 20, 5, 300))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("top-k");
  }

  @Test
  void aPlanTopKOutsideOneToTheMaximumIsRefused() {
    assertThatThrownBy(() -> build(1000, 150, 5, 20, 0, 300))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> build(1000, 150, 5, 20, 21, 300))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void aBlankCollectionBaseIsRefused() {
    assertThatThrownBy(
            () -> new KnowledgeProperties(" ", true, QDRANT, 1000, 150, 1_048_576L, 5, 20, 5, 300))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("collection-base");
  }

  @Test
  void theQdrantSettingsPrintWithoutTheKey() {
    KnowledgeProperties.Qdrant withKey =
        new KnowledgeProperties.Qdrant("http://qdrant:6333", "a-secret", Duration.ofSeconds(5));

    assertThat(withKey.toString()).doesNotContain("a-secret").contains("<redacted>");
  }

  private static KnowledgeProperties build(
      int chunkSize, int overlap, int defaultTopK, int maxTopK, int planTopK, int excerpt) {
    return new KnowledgeProperties(
        "knowledge_custom",
        true,
        QDRANT,
        chunkSize,
        overlap,
        1_048_576L,
        defaultTopK,
        maxTopK,
        planTopK,
        excerpt);
  }
}
