package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.knowledge.KnowledgeVectorStore.ChunkVector;
import com.travelassistant.knowledge.QdrantStub.Recorded;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Qdrant adapter over its REST API (FR3.2, C11): the request shapes, the parsing of replies,
 * and the refusals. The stub stands in for Qdrant 1.15; the integration test runs against a real
 * Qdrant.
 */
class QdrantVectorStoreTest {

  private static final String COLLECTION = "knowledge_test";
  private static final String DOCUMENT = "11111111-1111-1111-1111-111111111111";
  private static final String REVISION = "22222222-2222-2222-2222-222222222222";

  private QdrantStub stub;
  private QdrantVectorStore store;

  @BeforeEach
  void setUp() throws IOException {
    stub = new QdrantStub();
    store =
        new QdrantVectorStore(stub.url(), "", Duration.ofSeconds(2), JsonMapper.builder().build());
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void anAbsentCollectionHasNoStoredDimension() {
    stub.reply(404, "{\"status\":{\"error\":\"Not found\"}}");

    assertThat(store.storedDimension(COLLECTION)).isEmpty();
    assertThat(stub.received().get(0).method()).isEqualTo("GET");
    assertThat(stub.received().get(0).pathAndQuery()).isEqualTo("/collections/" + COLLECTION);
  }

  @Test
  void aPresentCollectionReportsItsVectorSize() {
    stub.reply(
        200,
        "{\"result\":{\"config\":{\"params\":{\"vectors\":{\"size\":1536,\"distance\":\"Cosine\"}}}}}");

    assertThat(store.storedDimension(COLLECTION)).contains(1536);
  }

  @Test
  void createCollectionSendsTheSizeAndCosineThenIndexesTheDocumentId() {
    store.createCollection(COLLECTION, 1536);

    Recorded create = stub.received().get(0);
    assertThat(create.method()).isEqualTo("PUT");
    assertThat(create.body()).contains("\"size\":1536").contains("\"distance\":\"Cosine\"");
    Recorded index = stub.received().get(1);
    assertThat(index.pathAndQuery()).isEqualTo("/collections/" + COLLECTION + "/index");
    assertThat(index.body())
        .contains("\"field_name\":\"documentId\"")
        .contains("\"field_schema\":\"keyword\"");
  }

  @Test
  void upsertSendsEveryChunkWithItsPayloadAndWritesInBatches() {
    List<ChunkVector> chunks =
        java.util.stream.IntStream.range(0, 150)
            .mapToObj(
                i ->
                    new ChunkVector(
                        DOCUMENT, REVISION, i, "chunk " + i, new float[] {0.5f, 0.5f, 0.5f}))
            .toList();

    store.upsert(COLLECTION, chunks);

    assertThat(stub.received()).hasSize(2);
    Recorded first = stub.received().get(0);
    assertThat(first.pathAndQuery()).isEqualTo("/collections/" + COLLECTION + "/points?wait=true");
    assertThat(first.body())
        .contains("\"documentId\":\"" + DOCUMENT + "\"")
        .contains("\"revisionId\":\"" + REVISION + "\"")
        .contains("\"chunkIndex\":0")
        .contains("\"text\":\"chunk 0\"");
  }

  @Test
  void searchReturnsTheHitsWithTheirPayloadInScoreOrder() {
    stub.reply(
        200,
        "{\"result\":{\"points\":["
            + "{\"id\":\"a\",\"score\":0.91,\"payload\":{\"documentId\":\""
            + DOCUMENT
            + "\",\"revisionId\":\""
            + REVISION
            + "\",\"text\":\"Paris museums\"}},"
            + "{\"id\":\"b\",\"score\":0.42,\"payload\":{\"documentId\":\""
            + DOCUMENT
            + "\",\"revisionId\":\""
            + REVISION
            + "\",\"text\":\"Bread\"}}"
            + "]},\"status\":\"ok\"}");

    List<KnowledgeVectorStore.VectorHit> hits =
        store.search(COLLECTION, new float[] {1f, 0f, 0f}, 5);

    assertThat(hits).hasSize(2);
    assertThat(hits.get(0).text()).isEqualTo("Paris museums");
    assertThat(hits.get(0).score()).isEqualTo(0.91f, org.assertj.core.api.Assertions.within(1e-6f));
    assertThat(hits.get(0).documentId()).isEqualTo(DOCUMENT);
    Recorded query = stub.received().get(0);
    assertThat(query.pathAndQuery()).isEqualTo("/collections/" + COLLECTION + "/points/query");
    assertThat(query.body()).contains("\"limit\":5").contains("\"with_payload\":true");
  }

  @Test
  void searchAcceptsTheListFormOfAReply() {
    stub.reply(
        200,
        "{\"result\":[{\"id\":\"a\",\"score\":0.5,\"payload\":{\"documentId\":\"x\",\"revisionId\":\"y\",\"text\":\"t\"}}]}");

    assertThat(store.search(COLLECTION, new float[] {1f}, 1)).hasSize(1);
  }

  @Test
  void deleteDocumentFiltersOnTheDocumentId() {
    store.deleteDocument(COLLECTION, DOCUMENT);

    Recorded delete = stub.received().get(0);
    assertThat(delete.pathAndQuery())
        .isEqualTo("/collections/" + COLLECTION + "/points/delete?wait=true");
    assertThat(delete.body())
        .contains("\"key\":\"documentId\"")
        .contains(DOCUMENT)
        .doesNotContain("must_not");
  }

  @Test
  void deleteOtherRevisionsKeepsTheNamedRevision() {
    store.deleteOtherRevisions(COLLECTION, DOCUMENT, REVISION);

    assertThat(stub.received().get(0).body())
        .contains("\"must_not\"")
        .contains("\"key\":\"revisionId\"")
        .contains(REVISION);
  }

  @Test
  void deleteRevisionMatchesOnlyTheNamedRevisionAndNeverDeletesOthers() {
    String winnerRevision = "33333333-3333-3333-3333-333333333333";
    store.deleteRevision(COLLECTION, DOCUMENT, REVISION);

    String body = stub.received().get(0).body();
    assertThat(body)
        .doesNotContain("must_not")
        .doesNotContain(winnerRevision)
        .contains("\"key\":\"documentId\"")
        .contains(DOCUMENT)
        .contains("\"key\":\"revisionId\"")
        .contains(REVISION);
  }

  @Test
  void theApiKeyIsSentWhenConfigured() throws IOException {
    try (QdrantStub keyed = new QdrantStub()) {
      keyed.reply(200, "{\"result\":{\"config\":{\"params\":{\"vectors\":{\"size\":3}}}}}");
      QdrantVectorStore withKey =
          new QdrantVectorStore(
              keyed.url(), "secret-key-value", Duration.ofSeconds(2), JsonMapper.builder().build());

      withKey.storedDimension(COLLECTION);

      assertThat(keyed.received().get(0).headers()).containsEntry("api-key", "secret-key-value");
    }
  }

  @Test
  void aServerErrorIsAVectorStoreExceptionWithoutTheBody() {
    stub.reply(500, "internal detail that must not leak");

    assertThatThrownBy(() -> store.search(COLLECTION, new float[] {1f}, 1))
        .isInstanceOf(VectorStoreException.class)
        .hasMessageContaining("HTTP 500")
        .satisfies(failure -> assertThat(failure.getMessage()).doesNotContain("internal detail"));
  }

  @Test
  void anUnreachableServerIsAVectorStoreException() throws IOException {
    String closedUrl;
    try (QdrantStub gone = new QdrantStub()) {
      closedUrl = gone.url();
    }
    QdrantVectorStore unreachable =
        new QdrantVectorStore(closedUrl, null, Duration.ofSeconds(1), JsonMapper.builder().build());

    assertThatThrownBy(() -> unreachable.storedDimension(COLLECTION))
        .isInstanceOf(VectorStoreException.class)
        .hasMessageContaining("Could not reach Qdrant");
  }

  @Test
  void aCollectionWithoutASizeIsRefused() {
    stub.reply(200, "{\"result\":{}}");

    assertThatThrownBy(() -> store.storedDimension(COLLECTION))
        .isInstanceOf(VectorStoreException.class);
  }

  @Test
  void theKeyIsNeverInTheSettingsPrintout() {
    KnowledgeProperties.Qdrant settings =
        new KnowledgeProperties.Qdrant(
            "http://qdrant:6333", "secret-key-value", Duration.ofSeconds(5));

    assertThat(settings.toString()).doesNotContain("secret-key-value").contains("<redacted>");
  }
}
