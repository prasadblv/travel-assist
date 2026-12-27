package com.travelassistant.identity;

import java.time.Instant;

/** Stores tokens ended by sign-out until they would have expired anyway (A-6, BR1.7, BR1.8). */
public interface TokenRevocationStore {

  /**
   * Tells whether a token id has been revoked.
   *
   * @param tokenId the token's {@code jti} claim
   * @return true when the token was revoked by sign-out
   */
  boolean isRevoked(String tokenId);

  /**
   * Records a revocation. Repeating a revocation of the same token is harmless.
   *
   * @param tokenId the token's {@code jti} claim
   * @param revokedAt when the sign-out happened
   * @param expiresAt when the token would have expired (copied from its {@code exp} claim)
   */
  void revoke(String tokenId, Instant revokedAt, Instant expiresAt);

  /**
   * Deletes revocation rows whose token would have expired by {@code now} (BR1.8).
   *
   * @param now the purge time
   * @return the number of rows removed
   */
  int deleteExpired(Instant now);
}
