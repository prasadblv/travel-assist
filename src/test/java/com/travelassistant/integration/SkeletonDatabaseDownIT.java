package com.travelassistant.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Database outage (BR1.13, R1.2, R1.5): once PostgreSQL is unreachable, a protected request is
 * refused with 503 DATABASE_UNAVAILABLE instead of being served on an unchecked token, and the
 * readiness probe reports DOWN. Kept in its own class because it stops the shared container.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class SkeletonDatabaseDownIT {

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  private static final String TRAVELLER_PASSWORD =
      TestSecrets.get("app.fixtures.traveller-password");

  @LocalServerPort private int port;
  @LocalManagementPort private int managementPort;

  @Test
  void databaseOutageRefusesProtectedRequestsAndFailsReadiness() {
    SkeletonHttp client = new SkeletonHttp(port);
    String token = client.signIn("traveller", TRAVELLER_PASSWORD);

    POSTGRES.stop();

    SkeletonHttp.Result refused =
        client.post("/api/v1/chat/messages", token, "{\"message\":\"Hello\"}");
    assertThat(refused.status()).as("body: %s", refused.body()).isEqualTo(503);
    assertThat(refused.body()).contains("DATABASE_UNAVAILABLE");

    SkeletonHttp.Result readiness =
        new SkeletonHttp(managementPort).get("/actuator/health/readiness");
    assertThat(readiness.status()).isEqualTo(503);
  }
}
