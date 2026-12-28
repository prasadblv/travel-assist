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
 * Owner-only plan access and cross-user isolation on every plan read, search, update, and delete
 * endpoint (BR2.5, BR2.6, BR2.13, NFR15).
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class OwnershipIT {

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
  void otherUserGets403AndUnknownIdsGet404AndListsStayIsolated() {
    PlanningHttp http = new PlanningHttp(port);
    String ownerToken =
        http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    String otherToken =
        http.signIn("administrator", TestSecrets.get("app.fixtures.administrator-password"));

    PlanningHttp.Result created =
        http.post(
            "/api/v1/travel/plans",
            ownerToken,
            "{\"destination\":\"XylophoneBayUnique\",\"startDate\":\"2027-09-01\",\"endDate\":\"2027-09-03\"}");
    assertThat(created.status()).as("body: %s", created.body()).isEqualTo(201);
    String planId = extractPlanId(created.body());

    assertThat(http.get("/api/v1/travel/plans/" + planId, otherToken).status()).isEqualTo(403);
    assertThat(http.get("/api/v1/travel/details?planId=" + planId, otherToken).body())
        .contains("NOT_OWNER");
    assertThat(http.get("/api/v1/travel/status?planId=" + planId, otherToken).status())
        .isEqualTo(403);
    assertThat(http.get("/api/v1/travel/available?planId=" + planId, otherToken).status())
        .isEqualTo(403);
    assertThat(
            http.put("/api/v1/travel/plans/" + planId, otherToken, "{\"status\":\"cancelled\"}")
                .status())
        .isEqualTo(403);
    assertThat(http.delete("/api/v1/travel/plans/" + planId, otherToken).status()).isEqualTo(403);

    assertThat(http.get("/api/v1/travel/plans?limit=100", otherToken).body())
        .doesNotContain(planId);
    assertThat(http.get("/api/v1/travel/search?q=XylophoneBayUnique", otherToken).body())
        .doesNotContain(planId);
    assertThat(http.get("/api/v1/travel/search?q=XylophoneBayUnique", ownerToken).body())
        .contains(planId);

    assertThat(
            http.get("/api/v1/travel/plans/00000000-0000-0000-0000-00000000beef", ownerToken)
                .status())
        .isEqualTo(404);
    assertThat(http.get("/api/v1/travel/plans/not-a-uuid", ownerToken).status()).isEqualTo(404);
    assertThat(http.get("/api/v1/travel/details", ownerToken).status()).isEqualTo(404);
  }

  @Test
  void invalidUpdateFieldsAreRefusedForOwner() {
    PlanningHttp http = new PlanningHttp(port);
    String token = http.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    PlanningHttp.Result created =
        http.post(
            "/api/v1/travel/plans",
            token,
            "{\"destination\":\"Nara\",\"startDate\":\"2027-09-01\",\"endDate\":\"2027-09-03\"}");
    String planId = extractPlanId(created.body());

    assertThat(http.put("/api/v1/travel/plans/" + planId, token, "{\"status\":\"bogus\"}").status())
        .isEqualTo(400);
    assertThat(
            http.put("/api/v1/travel/plans/" + planId, token, "{\"minimumHotelRating\":0}")
                .status())
        .isEqualTo(400);
  }

  private static String extractPlanId(String body) {
    Matcher m = Pattern.compile("\"planId\":\"([^\"]+)\"").matcher(body);
    assertThat(m.find()).isTrue();
    return m.group(1);
  }
}
