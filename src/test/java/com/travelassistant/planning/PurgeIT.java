package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TravelAssistantApplication;
import com.travelassistant.platform.PurgeResult;
import com.travelassistant.platform.PurgeScheduler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Daily retention purge against real PostgreSQL 15: verifies the U3 {@link
 * com.travelassistant.platform.PurgeOperation} bean is invoked by U1's scheduler, hard-deletes rows
 * older than 30 days with child rows first, keeps younger rows, and runs in bounded batches.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class PurgeIT {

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

  @Autowired private JdbcClient jdbc;
  @Autowired private DataSource dataSource;
  @Autowired private PurgeScheduler scheduler;
  @Autowired private PlatformTransactionManager transactions;

  @Test
  void schedulerBeanPurgesPlansAndConversationsOlderThanThirtyDaysAndKeepsYoungerOnes() {
    UUID owner = ownerId("traveller");
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    Instant old = now.minus(Duration.ofDays(45));

    UUID oldPlan = insertPlan(owner, old);
    UUID youngPlan = insertPlan(owner, now.minus(Duration.ofDays(2)));
    UUID oldConv = insertConversation(owner, old);
    UUID youngConv = insertConversation(owner, now.minus(Duration.ofDays(2)));
    insertMessage(oldConv, "old message", old, oldPlan);
    insertMessage(youngConv, "young message", now, youngPlan);

    PurgeResult first = scheduler.runOnce();
    assertThat(first.outcome()).isEqualTo(PurgeResult.Outcome.COMPLETED);

    assertThat(count("SELECT COUNT(*) FROM plan WHERE plan_id = ?", oldPlan)).isZero();
    assertThat(count("SELECT COUNT(*) FROM conversation WHERE conversation_id = ?", oldConv))
        .isZero();
    assertThat(
            count("SELECT COUNT(*) FROM conversation_message WHERE conversation_id = ?", oldConv))
        .isZero();
    assertThat(count("SELECT COUNT(*) FROM plan WHERE plan_id = ?", youngPlan)).isEqualTo(1);
    assertThat(count("SELECT COUNT(*) FROM conversation WHERE conversation_id = ?", youngConv))
        .isEqualTo(1);

    // Messages in surviving conversations lose the dangling plan link via FK / child ordering.
    UUID youngConvWithOldPlan = insertConversation(owner, now.minus(Duration.ofDays(1)));
    UUID oldPlan2 = insertPlan(owner, old);
    insertMessage(youngConvWithOldPlan, "kept text", now, oldPlan2);
    PlanningPurgeOperation batchOp =
        new PlanningPurgeOperation(JdbcClient.create(dataSource), 2, new SimpleMeterRegistry());
    TransactionTemplate template = new TransactionTemplate(transactions);
    int removed =
        template.execute(
            status ->
                batchOp.purgeExpired(
                    Instant.now().truncatedTo(ChronoUnit.DAYS).minus(Duration.ofDays(30))));
    assertThat(removed).isGreaterThanOrEqualTo(1);
    assertThat(count("SELECT COUNT(*) FROM plan WHERE plan_id = ?", oldPlan2)).isZero();
    assertThat(count("SELECT COUNT(*) FROM conversation_message WHERE text = ?", "kept text"))
        .isEqualTo(1);

    // Idempotency: a second run removes nothing new.
    PurgeResult second = scheduler.runOnce();
    assertThat(second.operationRowsRemoved()).isZero();
  }

  private UUID ownerId(String username) {
    return jdbc.sql("SELECT user_id FROM app_user WHERE username = :u")
        .param("u", username)
        .query(UUID.class)
        .single();
  }

  private UUID insertPlan(UUID owner, Instant createdAt) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "INSERT INTO plan (plan_id, owner_user_id, destination, start_date, end_date, "
                + "minimum_hotel_rating, status, created_at, content) VALUES "
                + "(:id, :owner, 'PurgeCity', DATE '2027-01-01', DATE '2027-01-02', 4, 'planned', "
                + ":createdAt, CAST('{\"narrative\":\"old\",\"knowledge\":[],\"knowledgeUnavailable\":false}' AS jsonb))")
        .param("id", id)
        .param("owner", owner)
        .param("createdAt", Timestamp.from(createdAt))
        .update();
    return id;
  }

  private UUID insertConversation(UUID owner, Instant createdAt) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "INSERT INTO conversation (conversation_id, owner_user_id, created_at) "
                + "VALUES (:id, :owner, :createdAt)")
        .param("id", id)
        .param("owner", owner)
        .param("createdAt", Timestamp.from(createdAt))
        .update();
    return id;
  }

  private UUID insertMessage(UUID conversationId, String text, Instant sentAt, UUID planId) {
    jdbc.sql(
            "INSERT INTO conversation_message (conversation_id, role, text, sent_at, plan_id) "
                + "VALUES (:c, 'USER', :text, :sentAt, :planId)")
        .param("c", conversationId)
        .param("text", text)
        .param("sentAt", Timestamp.from(sentAt))
        .param("planId", planId)
        .update();
    return planId;
  }

  private Integer count(String sql, UUID id) {
    return jdbc.sql(sql.replace("?", ":id")).param("id", id).query(Integer.class).single();
  }

  private Integer count(String sql, String text) {
    return jdbc.sql(sql.replace("?", ":text")).param("text", text).query(Integer.class).single();
  }
}
