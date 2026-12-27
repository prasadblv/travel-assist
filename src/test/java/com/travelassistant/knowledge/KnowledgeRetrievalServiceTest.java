package com.travelassistant.knowledge;

import static com.travelassistant.knowledge.DocumentServiceTest.assertRefusal;
import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.embedding.EmbeddingErrorCode;
import com.travelassistant.embedding.EmbeddingException;
import com.travelassistant.embedding.EmbeddingInputType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Administrator test retrieval and internal retrieval for plans (US4.2, US2.2; BR4.6, BR4.11,
 * BR4.13 to BR4.16). The fake index scores with a dot product, so the expected order is known.
 */
class KnowledgeRetrievalServiceTest {

  private static final String PARIS_MUSEUMS = "Paris museums: the Louvre, Orsay, and Rodin.";
  private static final String LYON_BREAD = "Lyon bread and bouchons for lunch.";

  private KnowledgeRig rig;

  @BeforeEach
  void setUp() {
    rig = new KnowledgeRig();
  }

  @Test
  void aTravellerCannotRunTheTestQueryAndNothingIsEmbedded() {
    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.traveller(), new KnowledgeSearchRequest("paris", null)),
        "ROLE_REQUIRED",
        null);
    assertThat(rig.embedding.inputTypes).isEmpty();
  }

  @Test
  void theTopKDefaultsToFiveWhenNoneIsGiven() {
    rig.load("Guide", PARIS_MUSEUMS);

    rig.retrieval.search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", null));

    assertThat(rig.vectors.lastLimit).isEqualTo(5);
  }

  @Test
  void aTopKOfZeroOrTwentyOneIsRefusedNamingTopK() {
    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 0)),
        "TOP_K_OUT_OF_RANGE",
        "topK");
    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 21)),
        "TOP_K_OUT_OF_RANGE",
        "topK");
  }

  @Test
  void aTopKOfTwentyIsAccepted() {
    rig.load("Guide", PARIS_MUSEUMS);

    rig.retrieval.search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 20));

    assertThat(rig.vectors.lastLimit).isEqualTo(20);
  }

  @Test
  void theQueryIsEmbeddedAsAQuery() {
    rig.load("Guide", PARIS_MUSEUMS);

    rig.retrieval.search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", null));

    assertThat(rig.embedding.inputTypes).last().isEqualTo(EmbeddingInputType.QUERY);
  }

  @Test
  void matchesComeHighestScoreFirstWithTitleAndExcerpt() {
    DocumentDocs docs = DocumentDocs.loaded(rig);

    List<KnowledgeMatch> matches =
        rig.retrieval
            .search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris museums", 5))
            .matches();

    assertThat(matches).isNotEmpty();
    assertThat(matches.get(0).documentId()).isEqualTo(docs.paris());
    assertThat(matches.get(0).title()).isEqualTo("Paris guide");
    assertThat(matches).isSortedAccordingTo((a, b) -> Float.compare(b.score(), a.score()));
  }

  @Test
  void theExcerptIsTheStartOfTheChunkNotTheWholeChunk() {
    KnowledgeRig small = new KnowledgeRig(KnowledgeRig.defaultProperties(5, 6));
    small.load("Guide", PARIS_MUSEUMS);

    KnowledgeMatch match =
        small
            .retrieval
            .search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 1))
            .matches()
            .get(0);

    assertThat(match.excerpt()).hasSize(6);
    assertThat(PARIS_MUSEUMS).startsWith(match.excerpt());
  }

  @Test
  void aStaleRevisionIsNotReturned() {
    DocumentDocs docs = DocumentDocs.loaded(rig);
    rig.vectors.upsert(
        "knowledge_test",
        List.of(
            new KnowledgeVectorStore.ChunkVector(
                docs.paris(),
                UUID.randomUUID().toString(),
                9,
                "Old Paris text",
                new float[] {1f, 0f, 0.1f})));

    List<KnowledgeMatch> matches =
        rig.retrieval
            .search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 20))
            .matches();

    assertThat(matches).noneMatch(match -> match.excerpt().startsWith("Old Paris text"));
  }

  @Test
  void vectorsOfADeletedDocumentAreNotReturned() {
    rig.vectors.upsert(
        "knowledge_test",
        List.of(
            new KnowledgeVectorStore.ChunkVector(
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                0,
                "Orphan Paris",
                new float[] {1f, 0f, 0.1f})));

    assertThat(
            rig.retrieval
                .search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 5))
                .matches())
        .isEmpty();
  }

  @Test
  void anEmptyKnowledgeBaseGivesNoMatchesNotAnError() {
    assertThat(
            rig.retrieval
                .search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", null))
                .matches())
        .isEmpty();
  }

  @Test
  void aBlankQueryIsRefusedNamingTheQuery() {
    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.administrator(), new KnowledgeSearchRequest("  ", null)),
        "VALIDATION_FAILED",
        "query");
  }

  @Test
  void planRetrievalUsesThePlanTopKAndPutsTheDestinationInTheQuery() {
    rig.load("Guide", PARIS_MUSEUMS);

    List<KnowledgeMatch> matches = rig.retrieval.retrieveForPlan("museums", "Paris");

    assertThat(rig.vectors.lastLimit).isEqualTo(5);
    assertThat(rig.embedding.texts).last().isEqualTo("Paris: museums");
    assertThat(rig.embedding.inputTypes).last().isEqualTo(EmbeddingInputType.QUERY);
    assertThat(matches).isNotEmpty();
    assertThat(matches).allSatisfy(match -> assertThat(match.title()).isEqualTo("Guide"));
  }

  @Test
  void planRetrievalWithNoMatchingKnowledgeIsAnEmptyListNotAnError() {
    assertThat(rig.retrieval.retrieveForPlan("beaches", null)).isEmpty();
  }

  @Test
  void anEmbeddingFailureOnSearchIsUnavailableAndCounted() {
    rig.embedding.failure =
        new EmbeddingException(EmbeddingErrorCode.EMBEDDING_UNAVAILABLE, "down");

    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", null)),
        "EMBEDDING_UNAVAILABLE",
        null);
    assertThat(
            rig.registry
                .counter("travel-agent.embedding.error", "code", "EMBEDDING_UNAVAILABLE")
                .count())
        .isEqualTo(1.0);
  }

  @Test
  void aVectorIndexFailureOnSearchIsUnavailable() {
    rig.vectors.failSearch = true;

    assertRefusal(
        () ->
            rig.retrieval.search(
                KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", null)),
        "VECTOR_STORE_UNAVAILABLE",
        null);
  }

  @Test
  void theSearchRatioCountsSearchesThatFoundACurrentMatch() {
    rig.load("Guide", PARIS_MUSEUMS);
    rig.load("Bread", LYON_BREAD);

    rig.retrieval.search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 1));
    rig.retrieval.search(KnowledgeRig.administrator(), new KnowledgeSearchRequest("paris", 1));

    assertThat(rig.metrics.hitRatio()).isEqualTo(1.0);
  }

  /** The ids of the two documents loaded by {@link #loaded}. */
  record DocumentDocs(String paris, String lyon) {

    static DocumentDocs loaded(KnowledgeRig rig) {
      String paris = rig.load("Paris guide", PARIS_MUSEUMS).documentId();
      String lyon = rig.load("Lyon bread", LYON_BREAD).documentId();
      return new DocumentDocs(paris, lyon);
    }
  }
}
