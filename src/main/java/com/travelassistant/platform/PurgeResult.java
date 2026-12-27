package com.travelassistant.platform;

/**
 * The outcome of one purge run.
 *
 * @param outcome whether the run completed, was skipped for the lock, or failed
 * @param tokenRevocationsRemoved expired token revocations removed
 * @param operationRowsRemoved rows removed by registered purge operations
 */
public record PurgeResult(Outcome outcome, int tokenRevocationsRemoved, long operationRowsRemoved) {

  /** How a purge run ended. */
  public enum Outcome {
    COMPLETED,
    PARTIAL,
    SKIPPED,
    FAILED
  }

  static PurgeResult completed(int tokenRevocationsRemoved, long operationRowsRemoved) {
    return new PurgeResult(Outcome.COMPLETED, tokenRevocationsRemoved, operationRowsRemoved);
  }

  static PurgeResult partial(int tokenRevocationsRemoved, long operationRowsRemoved) {
    return new PurgeResult(Outcome.PARTIAL, tokenRevocationsRemoved, operationRowsRemoved);
  }

  static PurgeResult skipped() {
    return new PurgeResult(Outcome.SKIPPED, 0, 0);
  }

  static PurgeResult failed() {
    return new PurgeResult(Outcome.FAILED, 0, 0);
  }
}
