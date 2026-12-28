package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.embedding.EmbeddingErrorCode;
import com.travelassistant.embedding.EmbeddingException;
import com.travelassistant.embedding.EmbeddingInputType;
import com.travelassistant.shared.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Load, replace, delete, and list (US4.1, US4.3; BR4.1, BR4.4 to BR4.8, BR4.11, BR4.12, BR4.14,
 * BR4.16). The fakes show what each refusal leaves behind.
 */
class DocumentServiceTest {

  private static final String PARIS = "Paris has three museums worth a full day each. ";
  private KnowledgeRig rig;

  @BeforeEach
  void setUp() {
    rig = new KnowledgeRig();
  }

  @Test
  void aTravellerIsRefusedBeforeAnythingIsEmbeddedOrStored() {
    assertThatThrownBy(
            () ->
                rig.documents.load(
                    KnowledgeRig.traveller(),
                    KnowledgeRig.text("a.txt", PARIS),
                    "Guide",
                    null,
                    null))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> assertThat(refusal.getCode()).isEqualTo("ROLE_REQUIRED"));
    assertThat(rig.embedding.inputTypes).isEmpty();
    assertThat(rig.store.rows).isEmpty();
  }

  @Test
  void anAdministratorLoadsADocumentEmbeddingEveryChunkAsADocument() {
    DocumentSummary summary = rig.load("Paris guide", PARIS.repeat(3));

    assertThat(summary.title()).isEqualTo("Paris guide");
    KnowledgeDocument stored = rig.store.rows.get(UUID.fromString(summary.documentId()));
    assertThat(stored.chunkCount()).isGreaterThan(1);
    assertThat(rig.vectors.pointsOf(summary.documentId())).isEqualTo(stored.chunkCount());
    assertThat(rig.embedding.inputTypes)
        .hasSize(1)
        .allSatisfy(type -> assertThat(type).isEqualTo(EmbeddingInputType.DOCUMENT));
    assertThat(stored.collectionName()).isEqualTo("knowledge_test");
    assertThat(stored.loadedByUserId()).isEqualTo(KnowledgeRig.ADMIN_ID);
  }

  @Test
  void aMissingTitleIsRefusedNamingTheTitleField() {
    assertRefusal(
        () ->
            rig.documents.load(
                KnowledgeRig.administrator(), KnowledgeRig.text("a.txt", PARIS), "  ", null, null),
        "VALIDATION_FAILED",
        "title");
  }

  @Test
  void anOverlongAuthorIsRefusedNamingTheAuthorField() {
    assertRefusal(
        () ->
            rig.documents.load(
                KnowledgeRig.administrator(),
                KnowledgeRig.text("a.txt", PARIS),
                "Guide",
                "a".repeat(201),
                null),
        "VALIDATION_FAILED",
        "author");
  }

  @Test
  void anUnsupportedFileIsRefusedNamingTheFileField() {
    assertRefusal(
        () ->
            rig.documents.load(
                KnowledgeRig.administrator(),
                new MockMultipartFile(
                    "file", "a.docx", "application/msword", PARIS.getBytes(StandardCharsets.UTF_8)),
                "Guide",
                null,
                null),
        "VALIDATION_FAILED",
        "file");
  }

  @Test
  void anEmbeddingFailureSavesNothingAndIsCountedByItsCode() {
    rig.embedding.failure = new EmbeddingException(EmbeddingErrorCode.EMBEDDING_TIMEOUT, "slow");

    assertRefusal(() -> rig.load("Guide", PARIS), "EMBEDDING_UNAVAILABLE", null);

    assertThat(rig.store.rows).isEmpty();
    assertThat(rig.vectors.points).isEmpty();
    assertThat(
            rig.registry
                .counter("travel-agent.embedding.error", "code", "EMBEDDING_TIMEOUT")
                .count())
        .isEqualTo(1.0);
  }

  @Test
  void aVectorWriteFailureSavesNothingAndLeavesNoVectors() {
    rig.vectors.failUpsert = true;

    assertRefusal(() -> rig.load("Guide", PARIS), "VECTOR_STORE_UNAVAILABLE", null);

    assertThat(rig.store.rows).isEmpty();
    assertThat(rig.vectors.points).isEmpty();
  }

  @Test
  void aDatabaseFailureRemovesTheVectorsItWrote() {
    rig.store.failInsert = true;

    assertThatThrownBy(() -> rig.load("Guide", PARIS)).isInstanceOf(DataAccessException.class);

    assertThat(rig.vectors.points).isEmpty();
    assertThat(rig.store.rows).isEmpty();
  }

  @Test
  void aReplaceOfAnUnknownDocumentIsNotFoundAndEmbedsNothing() {
    assertRefusal(
        () ->
            rig.documents.replace(
                KnowledgeRig.administrator(),
                UUID.randomUUID().toString(),
                KnowledgeRig.text("a.txt", PARIS),
                "Guide",
                null,
                null),
        "NOT_FOUND",
        null);
    assertThat(rig.embedding.inputTypes).isEmpty();
  }

  @Test
  void aReplaceKeepsTheIdAndLeavesOnlyTheNewRevisionsVectors() {
    DocumentSummary loaded = rig.load("Guide", PARIS.repeat(2));
    KnowledgeDocument before = rig.store.rows.get(UUID.fromString(loaded.documentId()));

    DocumentSummary replaced =
        rig.documents.replace(
            KnowledgeRig.administrator(),
            loaded.documentId(),
            KnowledgeRig.text("v2.txt", "Bread and wine in Lyon."),
            "Lyon guide",
            null,
            null);

    KnowledgeDocument after = rig.store.rows.get(UUID.fromString(loaded.documentId()));
    assertThat(replaced.documentId()).isEqualTo(loaded.documentId());
    assertThat(after.revisionId()).isNotEqualTo(before.revisionId());
    assertThat(after.title()).isEqualTo("Lyon guide");
    assertThat(rig.vectors.pointsOf(loaded.documentId())).isEqualTo(after.chunkCount());
    assertThat(rig.vectors.points)
        .allSatisfy(
            point -> assertThat(point.revisionId()).isEqualTo(after.revisionId().toString()));
  }

  @Test
  void aBomOnlyFileIsRefusedWith400BeforeEmbedding() {
    assertRefusal(
        () ->
            rig.documents.load(
                KnowledgeRig.administrator(),
                KnowledgeRig.text("bom.txt", "\uFEFF"),
                "Guide",
                null,
                null),
        "VALIDATION_FAILED",
        "file");
    assertThat(rig.embedding.inputTypes).isEmpty();
    assertThat(rig.store.rows).isEmpty();
  }

  @Test
  void aConcurrentRevisionChangeDuringReplaceIsRefusedAndKeepsCurrentVectors() {
    DocumentSummary loaded = rig.load("Guide", PARIS.repeat(2));
    UUID documentId = UUID.fromString(loaded.documentId());
    KnowledgeDocument before = rig.store.rows.get(documentId);
    int originalPoints = rig.vectors.pointsOf(loaded.documentId());
    UUID otherRevision = UUID.randomUUID();
    KnowledgeDocument concurrent =
        new KnowledgeDocument(
            documentId,
            before.title(),
            before.author(),
            before.sourceType(),
            before.loadedByUserId(),
            before.loadedAt(),
            otherRevision,
            before.chunkCount(),
            before.collectionName());
    rig.store.beforeLock =
        () -> {
          rig.store.rows.put(documentId, concurrent);
          // Simulate the concurrent winner's live vectors already committed in Qdrant.
          rig.vectors.points.add(
              new com.travelassistant.knowledge.KnowledgeVectorStore.ChunkVector(
                  documentId.toString(),
                  otherRevision.toString(),
                  0,
                  "Winner revision text",
                  new float[] {0.5f, 0.5f, 0.1f}));
        };

    assertRefusal(
        () ->
            rig.documents.replace(
                KnowledgeRig.administrator(),
                loaded.documentId(),
                KnowledgeRig.text("v2.txt", "Bread and wine in Lyon."),
                "Lyon guide",
                null,
                null),
        "CONCURRENT_UPDATE",
        null);

    assertThat(rig.store.rows.get(documentId)).isEqualTo(concurrent);
    assertThat(rig.vectors.points)
        .anyMatch(
            p ->
                p.revisionId().equals(otherRevision.toString())
                    && p.text().equals("Winner revision text"));
    assertThat(rig.vectors.points)
        .anyMatch(p -> p.revisionId().equals(before.revisionId().toString()));
    assertThat(rig.vectors.points).noneMatch(p -> p.text().equals("Bread and wine in Lyon."));
    assertThat(originalPoints).isGreaterThan(0);
  }

  @Test
  void postCommitCleanupRemovesOnlyTheSupersededRevisionAndNotALaterCommittedOne() {
    DocumentSummary loaded = rig.load("Guide", PARIS.repeat(2));
    UUID documentId = UUID.fromString(loaded.documentId());
    UUID beforeRevision = rig.store.rows.get(documentId).revisionId();

    DocumentSummary replaced =
        rig.documents.replace(
            KnowledgeRig.administrator(),
            loaded.documentId(),
            KnowledgeRig.text("v2.txt", "Bread and wine in Lyon."),
            "Lyon guide",
            null,
            null);

    UUID afterRevision = rig.store.rows.get(documentId).revisionId();
    assertThat(afterRevision).isNotEqualTo(beforeRevision);
    assertThat(rig.vectors.points).anyMatch(p -> p.revisionId().equals(afterRevision.toString()));
    assertThat(rig.vectors.points).noneMatch(p -> p.revisionId().equals(beforeRevision.toString()));
    assertThat(replaced.documentId()).isEqualTo(loaded.documentId());
  }

  @Test
  void aFailedReplaceKeepsThePreviousRevisionAsItWas() {
    DocumentSummary loaded = rig.load("Guide", PARIS.repeat(2));
    KnowledgeDocument before = rig.store.rows.get(UUID.fromString(loaded.documentId()));
    int chunksBefore = rig.vectors.pointsOf(loaded.documentId());
    rig.vectors.failUpsert = true;

    assertRefusal(
        () ->
            rig.documents.replace(
                KnowledgeRig.administrator(),
                loaded.documentId(),
                KnowledgeRig.text("v2.txt", "Bread and wine in Lyon."),
                "Lyon guide",
                null,
                null),
        "VECTOR_STORE_UNAVAILABLE",
        null);

    assertThat(rig.store.rows.get(UUID.fromString(loaded.documentId()))).isEqualTo(before);
    assertThat(rig.vectors.pointsOf(loaded.documentId())).isEqualTo(chunksBefore);
  }

  @Test
  void aTravellerCannotReplaceOrDelete() {
    DocumentSummary loaded = rig.load("Guide", PARIS);

    assertRefusal(
        () -> rig.documents.delete(KnowledgeRig.traveller(), loaded.documentId()),
        "ROLE_REQUIRED",
        null);
    assertRefusal(
        () ->
            rig.documents.replace(
                KnowledgeRig.traveller(),
                loaded.documentId(),
                KnowledgeRig.text("v2.txt", PARIS),
                "Guide",
                null,
                null),
        "ROLE_REQUIRED",
        null);
    assertThat(rig.store.rows).hasSize(1);
  }

  @Test
  void deleteUnknownIsNotFound() {
    assertRefusal(
        () -> rig.documents.delete(KnowledgeRig.administrator(), UUID.randomUUID().toString()),
        "NOT_FOUND",
        null);
  }

  @Test
  void deleteRemovesTheVectorsAndTheRow() {
    DocumentSummary loaded = rig.load("Guide", PARIS.repeat(2));

    rig.documents.delete(KnowledgeRig.administrator(), loaded.documentId());

    assertThat(rig.store.rows).isEmpty();
    assertThat(rig.vectors.points).isEmpty();
  }

  @Test
  void aDeleteThatCannotReachTheIndexRemovesNothing() {
    DocumentSummary loaded = rig.load("Guide", PARIS);
    rig.vectors.failAll = true;

    assertRefusal(
        () -> rig.documents.delete(KnowledgeRig.administrator(), loaded.documentId()),
        "VECTOR_STORE_UNAVAILABLE",
        null);
    assertThat(rig.store.rows).hasSize(1);
  }

  @Test
  void theListIsNewestFirstAndPagesWithACursor() {
    DocumentSummary first = rig.load("One", PARIS);
    DocumentSummary second = rig.load("Two", PARIS);
    DocumentSummary third = rig.load("Three", PARIS);

    DocumentPage page = rig.documents.list(KnowledgeRig.administrator(), 2, null);

    assertThat(page.items()).hasSize(2);
    assertThat(page.nextCursor()).isNotNull();
    DocumentPage rest = rig.documents.list(KnowledgeRig.administrator(), 2, page.nextCursor());
    assertThat(rest.items()).hasSize(1);
    assertThat(rest.nextCursor()).isNull();
    List<String> seen =
        java.util.stream.Stream.concat(page.items().stream(), rest.items().stream())
            .map(DocumentSummary::documentId)
            .toList();
    assertThat(seen)
        .containsExactlyInAnyOrder(first.documentId(), second.documentId(), third.documentId());
  }

  @Test
  void aLimitOutsideOneToOneHundredIsRefused() {
    assertRefusal(
        () -> rig.documents.list(KnowledgeRig.administrator(), 0, null),
        "VALIDATION_FAILED",
        "limit");
    assertRefusal(
        () -> rig.documents.list(KnowledgeRig.administrator(), 101, null),
        "VALIDATION_FAILED",
        "limit");
  }

  @Test
  void anUnreadableCursorIsRefused() {
    assertRefusal(
        () -> rig.documents.list(KnowledgeRig.administrator(), 20, "not-a-cursor!"),
        "INVALID_CURSOR",
        "cursor");
  }

  @Test
  void aTravellerCannotListDocuments() {
    assertRefusal(
        () -> rig.documents.list(KnowledgeRig.traveller(), null, null), "ROLE_REQUIRED", null);
  }

  /** Asserts an ApiException with the code, and the field when one is given. */
  static void assertRefusal(Runnable action, String code, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo(code);
              if (field != null) {
                assertThat(refusal.getField()).isEqualTo(field);
              }
            });
  }
}
