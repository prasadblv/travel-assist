package com.travelassistant.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Restart (R1.3, BR1.11): users, tokens and conversations survive a restart of the application
 * against the same database, and a token issued before the restart is still valid while the signing
 * key is unchanged.
 */
@Testcontainers
class SkeletonRestartIT {

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @Test
  void usersTokensAndConversationsSurviveARestartWithTheSameKey() {
    ConfigurableApplicationContext first = start();
    SkeletonHttp beforeRestart = new SkeletonHttp(localPort(first));
    String token =
        beforeRestart.signIn("traveller", TestSecrets.get("app.fixtures.traveller-password"));
    SkeletonHttp.Result started =
        beforeRestart.post("/api/v1/chat/messages", token, "{\"message\":\"Before restart\"}");
    assertThat(started.status()).isEqualTo(200);
    String conversationId = extract(started.body(), "conversationId");
    first.close();

    ConfigurableApplicationContext second = start();
    try {
      SkeletonHttp afterRestart = new SkeletonHttp(localPort(second));
      SkeletonHttp.Result continued =
          afterRestart.post(
              "/api/v1/chat/messages",
              token,
              "{\"conversationId\":\"" + conversationId + "\",\"message\":\"After restart\"}");
      assertThat(continued.status()).isEqualTo(200);
      assertThat(continued.body()).contains(conversationId);
    } finally {
      second.close();
    }
  }

  private static ConfigurableApplicationContext start() {
    // Command-line arguments outrank application.yml; SpringApplicationBuilder.properties would
    // not.
    String[] args = {
      "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
      "--spring.datasource.username=" + POSTGRES.getUsername(),
      "--spring.datasource.password=" + POSTGRES.getPassword(),
      "--server.port=0",
      "--management.server.port=0"
    };
    return new SpringApplicationBuilder(TravelAssistantApplication.class)
        .profiles("dev", "test")
        .run(args);
  }

  private static int localPort(ConfigurableApplicationContext context) {
    return Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
  }

  private static String extract(String json, String field) {
    String marker = "\"" + field + "\":\"";
    int start = json.indexOf(marker) + marker.length();
    return json.substring(start, json.indexOf('"', start));
  }
}
