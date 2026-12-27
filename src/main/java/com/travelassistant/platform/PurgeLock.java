package com.travelassistant.platform;

import java.util.Optional;

/**
 * A cluster-wide lock so only one replica runs the daily purge at a time. Holding the lease keeps
 * the lock; closing the lease releases it.
 */
public interface PurgeLock {

  /**
   * Tries to take the lock without waiting.
   *
   * @return a lease when this caller holds the lock, or empty when another replica holds it
   */
  Optional<Lease> tryAcquire();

  /** A held lock. Closing it releases the lock. */
  interface Lease extends AutoCloseable {

    @Override
    void close();
  }
}
