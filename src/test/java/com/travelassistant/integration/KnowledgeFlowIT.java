package com.travelassistant.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import com.travelassistant.embedding.EmbeddingCollections;
import com.travelassistant.embedding.EmbeddingProvider;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.knowledge.KnowledgeRetrieval;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The knowledge base against a real PostgreSQL 15 and a real Qdrant 1.15 (U4): the startup check
 * creates the collection, loads, replaces and deletes are visible to the test query at once, a
 * traveller is refused, a failed embedding saves nothing, and Planning gets the same matches the
 * administrator sees (US4.1 to US4.3, US2.2; BR4.6, BR4.9, BR4.11, BR4.16). The embedding provider
 * is a deterministic local stub, so no paid call is made.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class KnowledgeFlowIT {

  private static final String TRAVELLER_PASSWORD =
      TestSecrets.get("app.fixtures.traveller-password");
  private static final String ADMINISTRATOR_PASSWORD =
      TestSecrets.get("app.fixtures.administrator-password");
  private static final String COLLECTION =
      EmbeddingCollections.collectionName(
          "knowledge_custom", EmbeddingProvider.OPENAI, "text-embedding-3-small", 1536);
  private static final Pattern DOCUMENT_ID = Pattern.compile("\"documentId\":\"([0-9a-f-]{36})\"");

  private static final KnowledgeEmbeddingStub EMBEDDINGS = startEmbeddings();

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @Container
  static final GenericContainer<?> QDRANT =
      new GenericContainer<>(DockerImageName.parse("qdrant/qdrant:v1.15.1"))
          .withExposedPorts(6333)
          .waitingFor(Wait.forHttp("/readyz").forPort(6333));

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("app.knowledge.startup-check", () -> "true");
    registry.add("app.knowledge.qdrant.url", KnowledgeFlowIT::qdrantUrl);
    registry.add("app.embedding.openai.base-url", EMBEDDINGS::baseUrl);
  }

  @LocalServerPort private int port;
  @Autowired private KnowledgeRetrieval planRetrieval;

  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  @AfterAll
  static void stopStub() {
    EMBEDDINGS.close();
  }

  @BeforeEach
  void emptyTheKnowledgeBase() {
    EMBEDDINGS.failing.set(false);
    SkeletonHttp.Result listing = adminGet("/api/v1/kb/documents");
    assertThat(listing.status()).isEqualTo(200);
    for (String id : documentIds(listing.body())) {
      assertThat(adminDelete("/api/v1/kb/documents/" + id)).isEqualTo(204);
    }
  }

  @Test
  void theStartupCheckCreatedTheCollectionAtTheConfiguredSize() throws Exception {
    HttpResponse<String> collection =
        http.send(
            HttpRequest.newBuilder(URI.create(qdrantUrl() + "/collections/" + COLLECTION))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());

    assertThat(collection.statusCode()).isEqualTo(200);
    assertThat(collection.body()).contains("\"size\":1536").contains("Cosine");
  }

  @Test
  void aLoadedDocumentIsFoundByTheTestQueryAtOnce() {
    SkeletonHttp.Result loaded =
        loadDocument(
            "Lyon food guide",
            "lyon.txt",
            "Lyon bread and bouchons are served for lunch near the river.");

    assertThat(loaded.status()).isEqualTo(201);
    assertThat(loaded.body()).contains("\"title\":\"Lyon food guide\"");
    SkeletonHttp.Result found = search("bread lunch", 5);
    assertThat(found.status()).isEqualTo(200);
    assertThat(found.body()).contains("Lyon food guide").contains("\"excerpt\":");
  }

  @Test
  void aReplacedDocumentShowsItsNewTextAndNotTheOld() {
    String id =
        documentId(
            loadDocument("Paris", "paris.txt", "Paris museums include the Louvre and Orsay."));
    assertThat(search("louvre", 5).body()).contains(id);

    SkeletonHttp.Result replaced =
        replaceDocument(id, "Wine trail", "wine.txt", "Burgundy wine tasting takes all afternoon.");

    assertThat(replaced.status()).isEqualTo(200);
    assertThat(replaced.body()).contains("\"documentId\":\"" + id + "\"");
    // The id stays (same document, new revision); the old text must be gone.
    assertThat(search("louvre", 5).body()).doesNotContain("Paris museums include");
    assertThat(search("burgundy wine", 5).body()).contains("Wine trail");
  }

  @Test
  void aDeletedDocumentStopsAppearingInTheTestQuery() {
    String id =
        documentId(loadDocument("Rome", "rome.txt", "Rome has the Colosseum and ancient forums."));
    assertThat(search("colosseum", 5).body()).contains(id);

    assertThat(adminDelete("/api/v1/kb/documents/" + id)).isEqualTo(204);

    assertThat(search("colosseum", 5).body()).doesNotContain(id);
  }

  @Test
  void aTravellerCannotLoadAndNothingIsStored() {
    String traveller = new SkeletonHttp(port).signIn("traveller", TRAVELLER_PASSWORD);

    SkeletonHttp.Result refused =
        multipart("POST", "/api/v1/kb/load", traveller, "x.txt", "text", "Not allowed");

    assertThat(refused.status()).isEqualTo(403);
    assertThat(refused.body()).contains("ROLE_REQUIRED");
    assertThat(adminGet("/api/v1/kb/documents").body()).doesNotContain("Not allowed");
  }

  @Test
  void anEmbeddingOutageSavesNothingAndSaysSo() {
    EMBEDDINGS.failing.set(true);
    SkeletonHttp.Result refused;
    try {
      refused = loadDocument("Outage guide", "outage.txt", "Venice canals at dawn.");
    } finally {
      EMBEDDINGS.failing.set(false);
    }

    assertThat(refused.status()).isEqualTo(503);
    assertThat(refused.body()).contains("EMBEDDING_UNAVAILABLE");
    assertThat(adminGet("/api/v1/kb/documents").body()).doesNotContain("Outage guide");
  }

  @Test
  void planningGetsTheSameCurrentMatchesTheAdministratorSees() {
    loadDocument("Lyon cuisine", "cuisine.txt", "Lyon bread and bouchons for lunch.");

    List<KnowledgeMatch> matches = planRetrieval.retrieveForPlan("bread lunch", "Lyon");

    assertThat(matches).isNotEmpty();
    assertThat(matches.get(0).title()).isEqualTo("Lyon cuisine");
  }

  private SkeletonHttp.Result search(String query, int topK) {
    return new SkeletonHttp(port)
        .post(
            "/api/v1/kb/retrieve",
            adminToken(),
            "{\"query\":\"" + query + "\",\"topK\":" + topK + "}");
  }

  private SkeletonHttp.Result loadDocument(String title, String fileName, String content) {
    return multipart("POST", "/api/v1/kb/load", adminToken(), fileName, content, title);
  }

  private SkeletonHttp.Result replaceDocument(
      String id, String title, String fileName, String content) {
    return multipart("PUT", "/api/v1/kb/documents/" + id, adminToken(), fileName, content, title);
  }

  private String adminToken() {
    return new SkeletonHttp(port).signIn("administrator", ADMINISTRATOR_PASSWORD);
  }

  private SkeletonHttp.Result adminGet(String path) {
    return new SkeletonHttp(port).get(path, adminToken());
  }

  private int adminDelete(String path) {
    return RestClient.create("http://localhost:" + port)
        .delete()
        .uri(path)
        .headers(headers -> headers.setBearerAuth(adminToken()))
        .exchange((request, response) -> response.getStatusCode().value());
  }

  private SkeletonHttp.Result multipart(
      String method, String path, String token, String fileName, String content, String title) {
    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    parts.add("file", named(fileName, content));
    parts.add("title", title);
    RestClient client = RestClient.create("http://localhost:" + port);
    RestClient.RequestBodySpec request =
        ("PUT".equals(method) ? client.put() : client.post())
            .uri(path)
            .headers(headers -> headers.setBearerAuth(token))
            .contentType(MediaType.MULTIPART_FORM_DATA);
    return request.body(parts).exchange((req, response) -> toResult(response));
  }

  private static ByteArrayResource named(String fileName, String content) {
    return new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
      @Override
      public String getFilename() {
        return fileName;
      }
    };
  }

  private static SkeletonHttp.Result toResult(ClientHttpResponse response) throws IOException {
    String body = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
    return new SkeletonHttp.Result(response.getStatusCode().value(), body, response.getHeaders());
  }

  private static String documentId(SkeletonHttp.Result loaded) {
    var matcher = DOCUMENT_ID.matcher(loaded.body());
    assertThat(matcher.find()).isTrue();
    return matcher.group(1);
  }

  private static List<String> documentIds(String pageBody) {
    return DOCUMENT_ID.matcher(pageBody).results().map(match -> match.group(1)).distinct().toList();
  }

  private static String qdrantUrl() {
    return "http://" + QDRANT.getHost() + ":" + QDRANT.getMappedPort(6333);
  }

  private static KnowledgeEmbeddingStub startEmbeddings() {
    try {
      return new KnowledgeEmbeddingStub();
    } catch (IOException failure) {
      throw new IllegalStateException("The embedding stub could not start.", failure);
    }
  }
}
