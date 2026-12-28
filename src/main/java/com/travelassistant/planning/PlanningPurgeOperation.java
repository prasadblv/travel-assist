package com.travelassistant.planning;

import com.travelassistant.platform.PurgeOperation;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * U3's registered retention purge (BR2.9, contract C9, AC7.1.1, AC7.1.2). U1's {@code
 * PurgeScheduler} discovers this {@link PurgeOperation} bean and calls it with the 30-day UTC
 * cutoff. Inside one transaction with the {@code purge} row-level security scope, each batch
 * deletes child rows ({@code conversation_message} of expired conversations) first, then expired
 * conversations, then expired plans, bounded by {@code batchSize} per statement. Rows younger than
 * the cutoff are kept, and re-running is idempotent.
 */
@Component
public class PlanningPurgeOperation implements PurgeOperation {

  /** Default maximum rows per single delete statement. */
  static final int DEFAULT_BATCH_SIZE = 500;

  private final JdbcClient jdbc;
  private final int batchSize;
  private final MeterRegistry meters;

  /**
   * Creates the operation with the default batch size.
   *
   * @param jdbc application database client
   * @param meters metrics registry
   */
  @Autowired
  public PlanningPurgeOperation(JdbcClient jdbc, MeterRegistry meters) {
    this(jdbc, DEFAULT_BATCH_SIZE, meters);
  }

  /**
   * Creates the operation with a chosen batch size (used by tests to exercise multi-batch runs).
   *
   * @param jdbc application database client
   * @param batchSize maximum rows per delete statement; must be positive
   * @param meters metrics registry
   */
  PlanningPurgeOperation(JdbcClient jdbc, int batchSize, MeterRegistry meters) {
    if (batchSize < 1) {
      throw new IllegalArgumentException("Purge batch size must be positive.");
    }
    this.jdbc = jdbc;
    this.batchSize = batchSize;
    this.meters = meters;
  }

  @Override
  @Transactional
  public int purgeExpired(Instant cutoffUtc) {
    if (cutoffUtc == null) {
      throw new IllegalArgumentException("Purge cutoff must not be null.");
    }
    setScope("purge");
    int conversationsRemoved = 0;
    int plansRemoved = 0;
    try {
      boolean more;
      do {
        Timestamp cutoff = Timestamp.from(cutoffUtc);
        deleteChildMessages(cutoff);
        int conversations = deleteConversations(cutoff);
        int plans = deletePlans(cutoff);
        conversationsRemoved += conversations;
        plansRemoved += plans;
        more = conversations == batchSize || plans == batchSize;
      } while (more);
    } finally {
      setScope("");
    }
    if (plansRemoved > 0) {
      meters.counter("travel-agent.plan.purged").increment(plansRemoved);
    }
    return conversationsRemoved + plansRemoved;
  }

  private void deleteChildMessages(Timestamp cutoff) {
    jdbc.sql(
            "DELETE FROM conversation_message WHERE conversation_id IN ("
                + "SELECT conversation_id FROM conversation WHERE created_at < :cutoff "
                + "ORDER BY created_at LIMIT :batch)")
        .param("cutoff", cutoff)
        .param("batch", batchSize)
        .update();
  }

  private int deleteConversations(Timestamp cutoff) {
    return jdbc.sql(
            "DELETE FROM conversation WHERE conversation_id IN ("
                + "SELECT conversation_id FROM conversation WHERE created_at < :cutoff "
                + "ORDER BY created_at LIMIT :batch)")
        .param("cutoff", cutoff)
        .param("batch", batchSize)
        .update();
  }

  private int deletePlans(Timestamp cutoff) {
    jdbc.sql(
            "UPDATE conversation_message SET plan_id = NULL WHERE plan_id IN ("
                + "SELECT plan_id FROM plan WHERE created_at < :cutoff "
                + "ORDER BY created_at LIMIT :batch)")
        .param("cutoff", cutoff)
        .param("batch", batchSize)
        .update();
    return jdbc.sql(
            "DELETE FROM plan WHERE plan_id IN ("
                + "SELECT plan_id FROM plan WHERE created_at < :cutoff "
                + "ORDER BY created_at LIMIT :batch)")
        .param("cutoff", cutoff)
        .param("batch", batchSize)
        .update();
  }

  private void setScope(String scope) {
    jdbc.sql("SELECT set_config('app.scope', :value, true)")
        .param("value", scope)
        .query(String.class)
        .single();
  }
}
