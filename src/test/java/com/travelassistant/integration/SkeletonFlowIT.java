package com.travelassistant.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import com.travelassistant.platform.PurgeResult;
import com.travelassistant.platform.PurgeScheduler;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * End-to-end walking skeleton against a real PostgreSQL 15 container: sign-in, a protected call,
 * sign-out with the revoked token refused, chat with the owner check, the purge, and the probes on
 * the management port. No database mocks (test strategy: integration tests use a real database).
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class SkeletonFlowIT {

  private static final String TRAVELLER_PASSWORD =
      TestSecrets.get("app.fixtures.traveller-password");
  private static final String ADMINISTRATOR_PASSWORD =
      TestSecrets.get("app.fixtures.administrator-password");
  private static final String WRONG_PASSWORD = TestSecrets.get("test.credentials.wrong-password");

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @LocalServerPort private int port;
  @LocalManagementPort private int managementPort;
  @Autowired private DataSource dataSource;
  @Autowired private PurgeScheduler purgeScheduler;

  @Test
  void signInProtectedCallSignOutAndRevokedTokenRefused() {
    SkeletonHttp client = new SkeletonHttp(port);
    String token = client.signIn("traveller", TRAVELLER_PASSWORD);

    SkeletonHttp.Result served =
        client.post("/api/v1/chat/messages", token, "{\"message\":\"Hello\"}");
    assertThat(served.status()).isEqualTo(200);
    assertThat(served.body()).contains("\"conversationId\":\"").contains("trip").contains("plan");

    SkeletonHttp.Result loggedOut = client.post("/api/v1/logout", token, null);
    assertThat(loggedOut.status()).isEqualTo(204);

    SkeletonHttp.Result afterSignOut =
        client.post("/api/v1/chat/messages", token, "{\"message\":\"Still there?\"}");
    assertThat(afterSignOut.status()).isEqualTo(401);
    assertThat(afterSignOut.body()).contains("\"code\":\"TOKEN_INVALID\"");
  }

  @Test
  void protectedEndpointWithoutTokenIsRefusedAsTokenMissing() {
    SkeletonHttp.Result result =
        new SkeletonHttp(port).post("/api/v1/chat/messages", null, "{\"message\":\"Hi\"}");

    assertThat(result.status()).isEqualTo(401);
    assertThat(result.body()).contains("\"code\":\"TOKEN_MISSING\"");
  }

  @Test
  void wrongPasswordIsRefusedWithoutAHint() {
    SkeletonHttp.Result result =
        new SkeletonHttp(port)
            .post(
                "/api/v1/login",
                null,
                "{\"username\":\"traveller\",\"password\":\"" + WRONG_PASSWORD + "\"}");

    assertThat(result.status()).isEqualTo(401);
    assertThat(result.body()).contains("\"code\":\"CREDENTIALS_INVALID\"");
    assertThat(result.body()).doesNotContain("username is");
  }

  @Test
  void chatOwnerCheckRefusesAnotherUsersConversationAndUnknownIds() {
    SkeletonHttp client = new SkeletonHttp(port);
    String travellerToken = client.signIn("traveller", TRAVELLER_PASSWORD);
    String administratorToken = client.signIn("administrator", ADMINISTRATOR_PASSWORD);

    SkeletonHttp.Result started =
        client.post("/api/v1/chat/messages", travellerToken, "{\"message\":\"Start\"}");
    String conversationId = extract(started.body(), "conversationId");

    SkeletonHttp.Result notOwner =
        client.post(
            "/api/v1/chat/messages",
            administratorToken,
            "{\"conversationId\":\"" + conversationId + "\",\"message\":\"Peek\"}");
    assertThat(notOwner.status()).isEqualTo(403);
    assertThat(notOwner.body()).contains("\"code\":\"NOT_OWNER\"");

    SkeletonHttp.Result unknown =
        client.post(
            "/api/v1/chat/messages",
            travellerToken,
            "{\"conversationId\":\"00000000-0000-0000-0000-00000000dead\",\"message\":\"Hi\"}");
    assertThat(unknown.status()).isEqualTo(404);
    assertThat(unknown.body()).contains("\"code\":\"NOT_FOUND\"");
  }

  @Test
  void chatExchangeIsStoredAsUserAndAssistantMessages() {
    SkeletonHttp client = new SkeletonHttp(port);
    String token = client.signIn("traveller", TRAVELLER_PASSWORD);

    SkeletonHttp.Result reply =
        client.post("/api/v1/chat/messages", token, "{\"message\":\"Stored message\"}");
    String conversationId = extract(reply.body(), "conversationId");

    long messageCount =
        JdbcClient.create(dataSource)
            .sql(
                "SELECT COUNT(*) FROM conversation_message WHERE conversation_id = "
                    + "CAST(:conversationId AS uuid)")
            .param("conversationId", conversationId)
            .query(Long.class)
            .single();
    assertThat(messageCount).isEqualTo(2L);
  }

  @Test
  void purgeRemovesExpiredRevocationsAndASecondRunDeletesNothingNew() {
    JdbcClient.create(dataSource)
        .sql(
            "INSERT INTO token_revocation (token_id, revoked_at, expires_at) "
                + "VALUES ('expired-token-1', now() - interval '3 days', now() - interval '2 days')")
        .update();

    PurgeResult first = purgeScheduler.runOnce();
    PurgeResult second = purgeScheduler.runOnce();

    assertThat(first.tokenRevocationsRemoved()).isGreaterThanOrEqualTo(1);
    assertThat(second.tokenRevocationsRemoved()).isZero();
    assertThat(first.outcome()).isEqualTo(PurgeResult.Outcome.COMPLETED);
  }

  @Test
  void probesAndPublicPagesAreServed() {
    SkeletonHttp management = new SkeletonHttp(managementPort);
    SkeletonHttp.Result liveness = management.get("/actuator/health/liveness");
    assertThat(liveness.status()).as("body: %s", liveness.body()).isEqualTo(200);
    assertThat(management.get("/actuator/health/readiness").status()).isEqualTo(200);

    SkeletonHttp.Result page = new SkeletonHttp(port).get("/");
    assertThat(page.status()).isEqualTo(200);
    assertThat(page.body()).contains("data-testid=\"sign-in-form\"");
    assertThat(page.headers().getFirst("Content-Security-Policy")).contains("script-src 'self'");
  }

  /**
   * Review R-07 and R-03: the management port is the only place a probe is answered. The same probe
   * on the application port, which the ingress routes, is refused like any other endpoint without a
   * token. The token filter has no port concept; this test covers the port rule.
   */
  @Test
  void probesAreServedOnlyOnTheManagementPort() {
    SkeletonHttp.Result onApplicationPort = new SkeletonHttp(port).get("/actuator/health/liveness");
    assertThat(onApplicationPort.status()).isEqualTo(401);
    assertThat(onApplicationPort.body()).contains("\"code\":\"TOKEN_MISSING\"");

    assertThat(new SkeletonHttp(managementPort).get("/actuator/health/liveness").status())
        .isEqualTo(200);
  }

  private static String extract(String json, String field) {
    String marker = "\"" + field + "\":\"";
    int start = json.indexOf(marker) + marker.length();
    return json.substring(start, json.indexOf('"', start));
  }
}
