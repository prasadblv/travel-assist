package com.travelassistant.platform;

import java.time.Instant;

/**
 * A purge registered by an owning unit (contract C9, {@code PurgeOperation}). The scheduler calls
 * every registered operation with the cutoff (now minus 30 whole days in UTC, A-4) and the
 * operation deletes its own expired rows.
 */
public interface PurgeOperation {

  /**
   * Deletes rows older than the cutoff. Calling it again deletes nothing new.
   *
   * @param cutoffUtc rows older than this instant are removed
   * @return the number of rows removed
   */
  int purgeExpired(Instant cutoffUtc);
}
