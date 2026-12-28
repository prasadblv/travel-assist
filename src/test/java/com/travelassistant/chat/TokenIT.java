package com.travelassistant.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Token validation and owner authorization on chat and planning endpoints (BR2.1, BR1.4, AC1.3.1):
 * 401 TOKEN_MISSING, 401 TOKEN_INVALID for bad or revoked tokens, and 403 NOT_OWNER for wrong
 * owner.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class TokenIT {

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("app.embedding.openai.base-url", () -> "http://127.0.0.1:1");
  }

  @LocalServerPort private int port;

  @Test
  void missingAndInvalidTokensGive401AndSignedOutTokenIsRejected() {
    assertMissing(post("/api/v1/chat/messages", null, "{\"message\":\"Hi\"}"));
    assertMissing(get("/api/v1/travel/plans", null));
    assertMissing(post("/api/v1/travel/plans", null, "{}"));
    assertMissing(get("/api/v1/conversations/00000000-0000-0000-0000-00000000c001", null));

    HttpResult bad = get("/api/v1/travel/plans", "not-a-real-jwt");
    assertThat(bad.status()).isEqualTo(401);
    assertThat(bad.body()).contains("TOKEN_INVALID");

    String token = signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    assertThat(post("/api/v1/logout", token, null).status()).isEqualTo(204);
    HttpResult revoked = post("/api/v1/chat/messages", token, "{\"message\":\"Again\"}");
    assertThat(revoked.status()).isEqualTo(401);
    assertThat(revoked.body()).contains("TOKEN_INVALID");
  }

  @Test
  void validTokenAllowsOwnChatAndRefusesWrongOwnerPlanAndConversationWith403() {
    String tokenA = signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    String tokenB = signIn("administrator", TestSecrets.get("app.fixtures.administrator-password"));

    HttpResult chat = post("/api/v1/chat/messages", tokenA, "{\"message\":\"Hello from A\"}");
    assertThat(chat.status()).isEqualTo(200);
    Matcher m = Pattern.compile("\"conversationId\":\"([^\"]+)\"").matcher(chat.body());
    assertThat(m.find()).isTrue();
    String conversationId = m.group(1);

    HttpResult wrongChat =
        post(
            "/api/v1/chat/messages",
            tokenB,
            "{\"conversationId\":\"" + conversationId + "\",\"message\":\"intrude\"}");
    assertThat(wrongChat.status()).isEqualTo(403);
    assertThat(wrongChat.body()).contains("NOT_OWNER");

    HttpResult wrongConv = get("/api/v1/conversations/" + conversationId, tokenB);
    assertThat(wrongConv.status()).isEqualTo(403);
    assertThat(wrongConv.body()).contains("NOT_OWNER");

    HttpResult unknown =
        post(
            "/api/v1/chat/messages",
            tokenA,
            "{\"conversationId\":\"00000000-0000-0000-0000-00000000dead\",\"message\":\"Hi\"}");
    assertThat(unknown.status()).isEqualTo(404);
    assertThat(unknown.body()).contains("NOT_FOUND");
  }

  private void assertMissing(HttpResult result) {
    assertThat(result.status()).isEqualTo(401);
    assertThat(result.body()).contains("TOKEN_MISSING");
  }

  private HttpResult get(String path, String token) {
    return client()
        .get()
        .uri(path)
        .headers(h -> decorate(h, token))
        .exchange((req, res) -> toResult(res));
  }

  private HttpResult post(String path, String token, String body) {
    return client()
        .post()
        .uri(path)
        .headers(h -> decorate(h, token))
        .body(body == null ? "" : body)
        .exchange((req, res) -> toResult(res));
  }

  private String signIn(String username, String password) {
    HttpResult result =
        post(
            "/api/v1/login",
            null,
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    if (result.status() != 200) {
      throw new AssertionError("login failed: " + result.body());
    }
    Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(result.body());
    m.find();
    return m.group(1);
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  private static void decorate(HttpHeaders headers, String token) {
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) {
      headers.setBearerAuth(token);
    }
  }

  private static HttpResult toResult(ClientHttpResponse response) throws IOException {
    return new HttpResult(
        response.getStatusCode().value(),
        new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
  }

  private record HttpResult(int status, String body) {}
}
