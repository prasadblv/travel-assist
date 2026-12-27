package com.travelassistant.identity;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL implementation of {@link TokenRevocationStore} over {@code token_revocation}. */
@Repository
public class JdbcTokenRevocationStore implements TokenRevocationStore {

  private final JdbcClient jdbc;

  /**
   * Creates the store.
   *
   * @param jdbc the application database client
   */
  public JdbcTokenRevocationStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public boolean isRevoked(String tokenId) {
    return jdbc.sql("SELECT COUNT(*) FROM token_revocation WHERE token_id = :tokenId")
            .param("tokenId", tokenId)
            .query(Long.class)
            .single()
        > 0;
  }

  @Override
  public void revoke(String tokenId, Instant revokedAt, Instant expiresAt) {
    try {
      jdbc.sql(
              "INSERT INTO token_revocation (token_id, revoked_at, expires_at) "
                  + "VALUES (:tokenId, :revokedAt, :expiresAt)")
          .param("tokenId", tokenId)
          .param("revokedAt", Timestamp.from(revokedAt))
          .param("expiresAt", Timestamp.from(expiresAt))
          .update();
    } catch (DuplicateKeyException alreadyRevoked) {
      // The token is already revoked; the outcome the caller wants is already true.
    }
  }

  @Override
  public int deleteExpired(Instant now) {
    return jdbc.sql("DELETE FROM token_revocation WHERE expires_at < :now")
        .param("now", Timestamp.from(now))
        .update();
  }
}
