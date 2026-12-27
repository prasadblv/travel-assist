package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelassistant.identity.TokenRevocationStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

/** Daily purge (R1.4, BR1.8): lock, expired revocations, registered operations, failures. */
class PurgeSchedulerTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final Instant CUTOFF = NOW.truncatedTo(ChronoUnit.DAYS).minus(30, ChronoUnit.DAYS);

  private PurgeLock lock;
  private PurgeLock.Lease lease;
  private TokenRevocationStore revocations;
  private Clock clock;

  @BeforeEach
  void setUp() {
    lock = mock(PurgeLock.class);
    lease = mock(PurgeLock.Lease.class);
    revocations = mock(TokenRevocationStore.class);
    clock = Clock.fixed(NOW, ZoneOffset.UTC);
    when(lock.tryAcquire()).thenReturn(Optional.of(lease));
  }

  @Test
  void removesExpiredRevocationsAndCallsOperationsWithThirtyDayCutoffUnderTheLock() {
    PurgeOperation operation = mock(PurgeOperation.class);
    when(revocations.deleteExpired(NOW)).thenReturn(3);
    when(operation.purgeExpired(CUTOFF)).thenReturn(5);

    PurgeResult result = new PurgeScheduler(lock, revocations, List.of(operation), clock).runOnce();

    assertThat(result.outcome()).isEqualTo(PurgeResult.Outcome.COMPLETED);
    assertThat(result.tokenRevocationsRemoved()).isEqualTo(3);
    assertThat(result.operationRowsRemoved()).isEqualTo(5);
    verify(operation).purgeExpired(CUTOFF);
    verify(lease).close();
  }

  @Test
  void skipsThePurgeWhenAnotherReplicaHoldsTheLock() {
    when(lock.tryAcquire()).thenReturn(Optional.empty());

    PurgeResult result = new PurgeScheduler(lock, revocations, List.of(), clock).runOnce();

    assertThat(result.outcome()).isEqualTo(PurgeResult.Outcome.SKIPPED);
    verifyNoInteractions(revocations);
  }

  @Test
  void reportsFailureWhenTheDatabaseCannotTakeTheLock() {
    when(lock.tryAcquire()).thenThrow(new IllegalStateException("database unreachable"));

    PurgeResult result = new PurgeScheduler(lock, revocations, List.of(), clock).runOnce();

    assertThat(result.outcome()).isEqualTo(PurgeResult.Outcome.FAILED);
    verifyNoInteractions(revocations);
  }

  @Test
  void keepsRunningOtherOperationsWhenOneFailsAndReportsPartial() {
    PurgeOperation failing = mock(PurgeOperation.class);
    PurgeOperation working = mock(PurgeOperation.class);
    when(failing.purgeExpired(any())).thenThrow(new IllegalStateException("broken"));
    when(working.purgeExpired(any())).thenReturn(2);

    PurgeResult result =
        new PurgeScheduler(lock, revocations, List.of(failing, working), clock).runOnce();

    assertThat(result.outcome()).isEqualTo(PurgeResult.Outcome.PARTIAL);
    assertThat(result.operationRowsRemoved()).isEqualTo(2);
    verify(lease).close();
  }

  @Test
  void stillCallsOperationsWhenTheRevocationPurgeFails() {
    PurgeOperation operation = mock(PurgeOperation.class);
    when(revocations.deleteExpired(NOW))
        .thenThrow(new DataAccessResourceFailureException("database dropped"));
    when(operation.purgeExpired(CUTOFF)).thenReturn(4);

    PurgeResult result = new PurgeScheduler(lock, revocations, List.of(operation), clock).runOnce();

    assertThat(result.outcome()).isEqualTo(PurgeResult.Outcome.PARTIAL);
    assertThat(result.operationRowsRemoved()).isEqualTo(4);
    verify(lease).close();
  }

  @Test
  void secondRunDeletesNothingNew() {
    when(revocations.deleteExpired(NOW)).thenReturn(3, 0);
    PurgeScheduler scheduler = new PurgeScheduler(lock, revocations, List.of(), clock);

    assertThat(scheduler.runOnce().tokenRevocationsRemoved()).isEqualTo(3);
    assertThat(scheduler.runOnce().tokenRevocationsRemoved()).isEqualTo(0);
    verify(revocations, org.mockito.Mockito.times(2)).deleteExpired(NOW);
    verify(revocations, never()).deleteExpired(Instant.EPOCH);
  }
}
