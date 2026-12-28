package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
 * Full plan lifecycle against PostgreSQL 15: chat-triggered plan creation and persistence, direct
 * create, read, list, search, details, status, available dates, update, and delete.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class PlanIT {

  private static final Pattern FIELD_PATTERN = Pattern.compile("\"%s\":\"([^\"]+)\"");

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
  @Autowired private JdbcClient jdbc;

  @Test
  void chatRequestGeneratesAndPersistsPlanThenCrudEndpointsServeIt() {
    PlanningHttp http = new PlanningHttp(port);
    String token = http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));

    String chatBody =
        "{\"message\":\"Weekend in Porto with port wine\",\"minimumHotelRating\":4,"
            + "\"trip\":{\"destination\":\"Porto\",\"startDate\":\"2027-04-10\",\"endDate\":\"2027-04-12\",\"constraints\":\"wine\"}}";
    PlanningHttp.Result createdChat = http.post("/api/v1/chat/messages", token, chatBody);
    assertThat(createdChat.status()).as("body: %s", createdChat.body()).isEqualTo(200);
    assertThat(createdChat.body()).contains("\"plan\":{").doesNotContain("\"plan\":null");

    String planId = extract(createdChat.body(), "planId");
    String conversationId = extract(createdChat.body(), "conversationId");

    Integer planRows =
        jdbc.sql("SELECT COUNT(*) FROM plan WHERE plan_id = CAST(:id AS uuid)")
            .param("id", planId)
            .query(Integer.class)
            .single();
    assertThat(planRows).isEqualTo(1);
    Integer linkedMessages =
        jdbc.sql(
                "SELECT COUNT(*) FROM conversation_message WHERE conversation_id = CAST(:id AS uuid) AND plan_id = CAST(:planId AS uuid)")
            .param("id", conversationId)
            .param("planId", planId)
            .query(Integer.class)
            .single();
    assertThat(linkedMessages).isEqualTo(1);

    assertThat(http.get("/api/v1/travel/plans/" + planId, token).status()).isEqualTo(200);
    PlanningHttp.Result details = http.get("/api/v1/travel/details?planId=" + planId, token);
    assertThat(details.status()).isEqualTo(200);
    assertThat(details.body())
        .contains("\"availability\":\"none found\"")
        .contains("\"reviews\":\"none found\"")
        .contains("\"day\":1");

    PlanningHttp.Result status = http.get("/api/v1/travel/status?planId=" + planId, token);
    assertThat(status.status()).isEqualTo(200);
    assertThat(status.body()).contains("\"status\":\"draft\"");

    PlanningHttp.Result available = http.get("/api/v1/travel/available?planId=" + planId, token);
    assertThat(available.status()).isEqualTo(200);
    assertThat(available.body()).contains("2027-04-10", "2027-04-11", "2027-04-12");

    PlanningHttp.Result search = http.get("/api/v1/travel/search?q=porto", token);
    assertThat(search.status()).isEqualTo(200);
    assertThat(search.body()).contains(planId);

    PlanningHttp.Result update =
        http.put(
            "/api/v1/travel/plans/" + planId,
            token,
            "{\"status\":\"planned\",\"constraints\":\"wine and seafood\"}");
    assertThat(update.status()).as("body: %s", update.body()).isEqualTo(200);
    assertThat(update.body()).contains("\"status\":\"planned\"").contains("wine and seafood");
    assertThat(http.get("/api/v1/travel/status?planId=" + planId, token).body())
        .contains("\"status\":\"planned\"");

    PlanningHttp.Result deleted = http.delete("/api/v1/travel/plans/" + planId, token);
    assertThat(deleted.status()).isEqualTo(204);
    assertThat(http.get("/api/v1/travel/plans/" + planId, token).status()).isEqualTo(404);
  }

  @Test
  void contractShapedPlainTextTripWithoutTripFieldCreatesAndPersistsPlan() {
    PlanningHttp http = new PlanningHttp(port);
    String token = http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));

    PlanningHttp.Result first =
        http.post("/api/v1/chat/messages", token, "{\"message\":\"Plan a 3-day trip to Kyoto\"}");
    assertThat(first.status()).as("body: %s", first.body()).isEqualTo(200);
    assertThat(first.body()).contains("\"plan\":{").doesNotContain("\"plan\":null");
    assertThat(first.body()).contains("\"destination\":\"Kyoto\"");

    String conversationId = extract(first.body(), "conversationId");
    String planId = extract(first.body(), "planId");
    assertThat(
            jdbc.sql(
                    "SELECT COUNT(*) FROM plan WHERE plan_id = CAST(:id AS uuid) AND destination = 'Kyoto'")
                .param("id", planId)
                .query(Integer.class)
                .single())
        .isEqualTo(1);

    // Multi-turn in the same conversation: another message-only trip builds on prior context.
    String secondBody =
        "{\"conversationId\":\""
            + conversationId
            + "\",\"message\":\"Plan a 2-day trip to Kyoto with tea houses\"}";
    PlanningHttp.Result second = http.post("/api/v1/chat/messages", token, secondBody);
    assertThat(second.status()).as("body: %s", second.body()).isEqualTo(200);
    assertThat(second.body()).contains("\"plan\":{");
    assertThat(extract(second.body(), "conversationId")).isEqualTo(conversationId);
    String secondPlanId = extract(second.body(), "planId");
    assertThat(secondPlanId).isNotEqualTo(planId);

    PlanningHttp.Result history = http.get("/api/v1/conversations/" + conversationId, token);
    assertThat(history.status()).isEqualTo(200);
    assertThat(history.body()).contains("Plan a 3-day trip to Kyoto").contains("tea houses");

    PlanningHttp.Result nonTravel =
        http.post("/api/v1/chat/messages", token, "{\"message\":\"Hello\"}");
    assertThat(nonTravel.status()).isEqualTo(200);
    assertThat(nonTravel.body()).contains("\"plan\":null");
  }

  @Test
  void directCreateListPagingAndValidationWork() {
    PlanningHttp http = new PlanningHttp(port);
    String token =
        http.signIn("administrator", TestSecrets.get("app.fixtures.administrator-password"));

    for (String city : new String[] {"Braga", "Coimbra"}) {
      PlanningHttp.Result created =
          http.post(
              "/api/v1/travel/plans",
              token,
              "{\"destination\":\""
                  + city
                  + "\",\"startDate\":\"2027-05-01\",\"endDate\":\"2027-05-02\"}");
      assertThat(created.status()).as("body: %s", created.body()).isEqualTo(201);
    }

    PlanningHttp.Result firstPage = http.get("/api/v1/travel/plans?limit=1", token);
    assertThat(firstPage.status()).isEqualTo(200);
    String cursor = extract(firstPage.body(), "nextCursor");
    PlanningHttp.Result secondPage =
        http.get("/api/v1/travel/plans?limit=1&cursor=" + cursor, token);
    assertThat(secondPage.status()).isEqualTo(200);

    assertThat(http.get("/api/v1/travel/plans?limit=0", token).status()).isEqualTo(400);
    assertThat(http.get("/api/v1/travel/plans?cursor=not-base64!", token).body())
        .contains("INVALID_CURSOR");
    assertThat(http.get("/api/v1/travel/search?q=", token).body()).contains("VALIDATION_FAILED");

    PlanningHttp.Result noCity =
        http.post(
            "/api/v1/travel/plans",
            token,
            "{\"destination\":\"  \",\"startDate\":\"2027-05-01\",\"endDate\":\"2027-05-02\"}");
    assertThat(noCity.status()).isEqualTo(400);
    assertThat(noCity.body()).contains("NO_DESTINATION");

    PlanningHttp.Result badRating =
        http.post(
            "/api/v1/travel/plans",
            token,
            "{\"destination\":\"Aveiro\",\"startDate\":\"2027-05-01\",\"endDate\":\"2027-05-02\",\"minimumHotelRating\":8}");
    assertThat(badRating.status()).isEqualTo(400);
    assertThat(badRating.body()).contains("minimumHotelRating");

    PlanningHttp.Result reversedDates =
        http.post(
            "/api/v1/travel/plans",
            token,
            "{\"destination\":\"Aveiro\",\"startDate\":\"2027-05-03\",\"endDate\":\"2027-05-02\"}");
    assertThat(reversedDates.status()).isEqualTo(400);
  }

  private static String extract(String json, String field) {
    java.util.regex.Matcher matcher =
        Pattern.compile(String.format(FIELD_PATTERN.pattern(), field)).matcher(json);
    if (!matcher.find()) {
      throw new AssertionError("Missing field " + field + " in " + json);
    }
    return matcher.group(1);
  }
}
