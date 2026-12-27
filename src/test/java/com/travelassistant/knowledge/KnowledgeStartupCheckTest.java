package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.embedding.EmbeddingException;
import com.travelassistant.knowledge.KnowledgeFakes.InMemoryVectorStore;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Startup check of the knowledge collection (BR4.9, CR2.2): it creates an absent collection,
 * accepts a matching one, and refuses to start on a dimension mismatch or an unreachable index.
 */
class KnowledgeStartupCheckTest {

  private static final KnowledgeCollection COLLECTION =
      new KnowledgeCollection("knowledge_test", 3);

  private InMemoryVectorStore vectors;

  @BeforeEach
  void setUp() {
    vectors = new InMemoryVectorStore();
  }

  @Test
  void anAbsentCollectionIsCreatedWithTheConfiguredDimension() {
    new KnowledgeStartupCheck(vectors, COLLECTION, properties(true)).run(null);

    assertThat(vectors.collections).containsEntry("knowledge_test", 3);
  }

  @Test
  void aMatchingCollectionIsAcceptedAndNotRecreated() {
    vectors.collections.put("knowledge_test", 3);

    new KnowledgeStartupCheck(vectors, COLLECTION, properties(true)).run(null);

    assertThat(vectors.collections).containsEntry("knowledge_test", 3);
  }

  @Test
  void aDimensionMismatchRefusesToStart() {
    vectors.collections.put("knowledge_test", 1536);

    assertThatThrownBy(
            () -> new KnowledgeStartupCheck(vectors, COLLECTION, properties(true)).run(null))
        .isInstanceOf(EmbeddingException.class);
  }

  @Test
  void anUnreachableIndexRefusesToStartWithAClearMessage() {
    vectors.failAll = true;

    assertThatThrownBy(
            () -> new KnowledgeStartupCheck(vectors, COLLECTION, properties(true)).run(null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Qdrant could not be reached");
  }

  @Test
  void theCheckCanBeSwitchedOffForTests() {
    vectors.failAll = true;

    new KnowledgeStartupCheck(vectors, COLLECTION, properties(false)).run(null);

    assertThat(vectors.collections).isEmpty();
  }

  private static KnowledgeProperties properties(boolean startupCheck) {
    return new KnowledgeProperties(
        "knowledge_test",
        startupCheck,
        new KnowledgeProperties.Qdrant("http://unused.test", "", Duration.ofSeconds(1)),
        1000,
        150,
        1_048_576L,
        5,
        20,
        5,
        300);
  }
}
