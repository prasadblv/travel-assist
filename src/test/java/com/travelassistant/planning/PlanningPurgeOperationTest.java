package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Unit checks of purge operation guards and JDBC orchestration; batch SQL runs in PurgeIT. */
class PlanningPurgeOperationTest {

  @Test
  void refusesNonPositiveBatchSizeOrNullCutoff() {
    JdbcClient jdbc = mock(JdbcClient.class);
    SimpleMeterRegistry meters = new SimpleMeterRegistry();
    assertThatThrownBy(() -> new PlanningPurgeOperation(jdbc, 0, meters))
        .isInstanceOf(IllegalArgumentException.class);
    PlanningPurgeOperation operation = new PlanningPurgeOperation(jdbc, 10, meters);
    assertThatThrownBy(() -> operation.purgeExpired(null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void runsInPurgeScopeAndReportsZeroWhenNothingExpired() {
    JdbcClient jdbc = mock(JdbcClient.class);
    JdbcClient.StatementSpec statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
    when(jdbc.sql(anyString())).thenReturn(statement);
    JdbcClient.MappedQuerySpec<String> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(statement.query(String.class)).thenReturn(mapped);
    when(mapped.single()).thenReturn("");
    when(statement.update()).thenReturn(0);

    SimpleMeterRegistry meters = new SimpleMeterRegistry();
    PlanningPurgeOperation operation = new PlanningPurgeOperation(jdbc, 25, meters);

    assertThat(operation.purgeExpired(Instant.parse("2026-12-01T00:00:00Z"))).isZero();
    verify(statement, atLeastOnce()).param("batch", 25);
    assertThat(meters.counter("travel-agent.plan.purged").count()).isZero();
  }
}
