package com.travelassistant.platform;

import com.travelassistant.identity.TokenRevocationStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Daily purge (R1.4). Under the cluster-wide lock it removes token revocations past their expiry
 * (BR1.8) and calls each registered purge operation with the 30-day cutoff (C9). A failure is
 * logged and the purge runs again the next day; the purge is idempotent.
 */
@Component
public class PurgeScheduler {

  /** Retention used as the cutoff for registered purge operations (A-4, AC7.1.1). */
  static final Duration RETENTION = Duration.ofDays(30);

  private static final Logger LOG = LoggerFactory.getLogger(PurgeScheduler.class);

  private final PurgeLock lock;
  private final TokenRevocationStore revocations;
  private final List<PurgeOperation> operations;
  private final Clock clock;

  /**
   * Creates the scheduler with the purge operations registered in the application context. With
   * none registered, only the token revocations are purged.
   *
   * @param lock cluster-wide lock
   * @param revocations token revocation store
   * @param operations provider of the purge operations registered by owning units
   * @param clock source of time
   */
  @Autowired
  public PurgeScheduler(
      PurgeLock lock,
      TokenRevocationStore revocations,
      ObjectProvider<PurgeOperation> operations,
      Clock clock) {
    this(lock, revocations, operations.orderedStream().toList(), clock);
  }

  /**
   * Creates the scheduler with an explicit list of purge operations.
   *
   * @param lock cluster-wide lock
   * @param revocations token revocation store
   * @param operations purge operations to call
   * @param clock source of time
   */
  PurgeScheduler(
      PurgeLock lock,
      TokenRevocationStore revocations,
      List<PurgeOperation> operations,
      Clock clock) {
    this.lock = lock;
    this.revocations = revocations;
    this.operations = operations;
    this.clock = clock;
  }

  /** Runs the purge on the schedule set by {@code app.purge.cron}. */
  @Scheduled(cron = "${app.purge.cron}")
  public void purgeDaily() {
    runOnce();
  }

  /**
   * Runs one purge if this replica can take the lock.
   *
   * @return the outcome, with the counts removed
   */
  public PurgeResult runOnce() {
    Optional<PurgeLock.Lease> lease;
    try {
      lease = lock.tryAcquire();
    } catch (IllegalStateException unreachable) {
      LOG.error("purge did not run: {}", unreachable.getMessage());
      return PurgeResult.failed();
    }
    if (lease.isEmpty()) {
      LOG.info("purge skipped: another replica holds the purge lock");
      return PurgeResult.skipped();
    }
    try (PurgeLock.Lease held = lease.get()) {
      return purge(clock.instant());
    }
  }

  /**
   * Removes expired revocations and calls each registered operation. Each step is attempted even
   * when an earlier one fails.
   *
   * @param now the purge time
   * @return the outcome
   */
  PurgeResult purge(Instant now) {
    boolean completed = true;
    int tokenRevocationsRemoved = 0;
    try {
      tokenRevocationsRemoved = revocations.deleteExpired(now);
      LOG.info("purge removed expired token revocations: count={}", tokenRevocationsRemoved);
    } catch (RuntimeException failure) {
      completed = false;
      LOG.error("purge of token revocations failed; it will run again tomorrow", failure);
    }
    Instant cutoff = now.truncatedTo(ChronoUnit.DAYS).minus(RETENTION);
    long operationRowsRemoved = 0;
    for (PurgeOperation operation : operations) {
      try {
        operationRowsRemoved += operation.purgeExpired(cutoff);
      } catch (RuntimeException failure) {
        completed = false;
        LOG.error("registered purge operation failed; it will run again tomorrow", failure);
      }
    }
    return completed
        ? PurgeResult.completed(tokenRevocationsRemoved, operationRowsRemoved)
        : PurgeResult.partial(tokenRevocationsRemoved, operationRowsRemoved);
  }
}
