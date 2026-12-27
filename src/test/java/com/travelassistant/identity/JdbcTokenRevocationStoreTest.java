package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The revocation store over {@code token_revocation}, with the JDBC client mocked at the store
 * boundary. Real SQL is covered by the integration tests against PostgreSQL.
 */
class JdbcTokenRevocationStoreTest {

  private static final Instant REVOKED_AT = Instant.parse("2026-12-25T10:00:00Z");
  private static final Instant EXPIRES_AT = Instant.parse("2026-12-25T11:00:00Z");

  private JdbcClient jdbc;
  private JdbcClient.StatementSpec statement;
  private JdbcTokenRevocationStore store;

  @BeforeEach
  void setUp() {
    jdbc = mock(JdbcClient.class);
    statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
    when(jdbc.sql(anyString())).thenReturn(statement);
    store = new JdbcTokenRevocationStore(jdbc);
  }

  @Test
  void aRevokedTokenIdIsReportedAsRevoked() {
    stubCount(1L);

    assertThat(store.isRevoked("token-1")).isTrue();
    verify(statement).param("tokenId", "token-1");
  }

  @Test
  void aTokenIdWithNoRowIsNotRevoked() {
    stubCount(0L);

    assertThat(store.isRevoked("token-2")).isFalse();
  }

  @Test
  void revokeStoresTheTokenIdAndBothTimes() {
    store.revoke("token-3", REVOKED_AT, EXPIRES_AT);

    verify(statement).param("tokenId", "token-3");
    verify(statement).param("revokedAt", Timestamp.from(REVOKED_AT));
    verify(statement).param("expiresAt", Timestamp.from(EXPIRES_AT));
    verify(statement).update();
  }

  @Test
  void revokingAnAlreadyRevokedTokenIsNotAnError() {
    doThrow(new DuplicateKeyException("token_revocation_pkey")).when(statement).update();

    store.revoke("token-4", REVOKED_AT, EXPIRES_AT);
  }

  @Test
  void deleteExpiredReturnsTheNumberOfRowsRemoved() {
    when(statement.update()).thenReturn(3);

    assertThat(store.deleteExpired(EXPIRES_AT)).isEqualTo(3);
    verify(statement).param("now", Timestamp.from(EXPIRES_AT));
  }

  private void stubCount(long count) {
    JdbcClient.MappedQuerySpec<Long> counted = mock(JdbcClient.MappedQuerySpec.class);
    when(counted.single()).thenReturn(count);
    org.mockito.Mockito.doReturn(counted).when(statement).query(Long.class);
  }
}
