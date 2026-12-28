package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Conversation history endpoints against PostgreSQL 15: owner-only retrieval, list paging, and
 * BR2.2 ask-once destination flow over HTTP.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class ConversationIT {

  private static final Pattern ID_PATTERN = Pattern.compile("\"conversationId\":\"([^\"]+)\"");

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
  void ownerRetrievesConversationAndListWhileOtherUserIsRefused() {
    PlanningHttp http = new PlanningHttp(port);
    String ownerToken =
        http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    String otherToken =
        http.signIn("administrator", TestSecrets.get("app.fixtures.administrator-password"));

    PlanningHttp.Result started =
        http.post("/api/v1/chat/messages", ownerToken, "{\"message\":\"Tell me about Kanazawa\"}");
    assertThat(started.status()).isEqualTo(200);
    Matcher m = ID_PATTERN.matcher(started.body());
    assertThat(m.find()).isTrue();
    String conversationId = m.group(1);

    PlanningHttp.Result own = http.get("/api/v1/conversations/" + conversationId, ownerToken);
    assertThat(own.status()).isEqualTo(200);
    assertThat(own.body()).contains("Tell me about Kanazawa").contains("\"role\":\"USER\"");

    assertThat(http.get("/api/v1/travel/conversations/" + conversationId, ownerToken).status())
        .isEqualTo(200);

    PlanningHttp.Result list = http.get("/api/v1/conversations?limit=5", ownerToken);
    assertThat(list.status()).isEqualTo(200);
    assertThat(list.body()).contains(conversationId);

    PlanningHttp.Result other = http.get("/api/v1/conversations/" + conversationId, otherToken);
    assertThat(other.status()).isEqualTo(403);
    assertThat(other.body()).contains("NOT_OWNER");

    assertThat(
            http.get("/api/v1/conversations/00000000-0000-0000-0000-00000000dead", ownerToken)
                .status())
        .isEqualTo(404);
    assertThat(http.get("/api/v1/conversations/not-a-uuid", ownerToken).status()).isEqualTo(404);
  }

  @Test
  void missingDestinationAskOnceFlowWorksOverHttpWithoutSavingPlans() {
    PlanningHttp http = new PlanningHttp(port);
    String token = http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));

    String body =
        "{\"trip\":{\"destination\":\"\",\"startDate\":\"2027-04-10\",\"endDate\":\"2027-04-11\"}}";
    PlanningHttp.Result first = http.post("/api/v1/chat/messages", token, body);
    assertThat(first.status()).isEqualTo(200);
    assertThat(first.body())
        .contains("Which city would you like to plan for?")
        .contains("\"plan\":null");
    Matcher m = ID_PATTERN.matcher(first.body());
    assertThat(m.find()).isTrue();
    String conversationId = m.group(1);

    String followUp =
        "{\"conversationId\":\""
            + conversationId
            + "\",\"trip\":{\"destination\":null,\"startDate\":null,\"endDate\":null}}";
    PlanningHttp.Result second = http.post("/api/v1/chat/messages", token, followUp);
    assertThat(second.status()).isEqualTo(400);
    assertThat(second.body()).contains("NO_DESTINATION");

    // Message-only contract body without trip: same BR2.2 ask-once then NO_DESTINATION flow.
    PlanningHttp.Result plainFirst =
        http.post("/api/v1/chat/messages", token, "{\"message\":\"I want to plan a holiday\"}");
    assertThat(plainFirst.status()).isEqualTo(200);
    assertThat(plainFirst.body())
        .contains("Which city would you like to plan for?")
        .contains("\"plan\":null");
    Matcher m2 = ID_PATTERN.matcher(plainFirst.body());
    assertThat(m2.find()).isTrue();
    String plainConversation = m2.group(1);
    PlanningHttp.Result plainSecond =
        http.post(
            "/api/v1/chat/messages",
            token,
            "{\"conversationId\":\""
                + plainConversation
                + "\",\"message\":\"Plan a trip for me\"}");
    assertThat(plainSecond.status()).isEqualTo(400);
    assertThat(plainSecond.body()).contains("NO_DESTINATION");
  }
}
