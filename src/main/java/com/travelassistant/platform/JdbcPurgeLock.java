package com.travelassistant.platform;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * PostgreSQL advisory-lock implementation of {@link PurgeLock}. The session-level lock is held on
 * one connection for the whole purge, so the lock and its release use the same session.
 */
@Component
public class JdbcPurgeLock implements PurgeLock {

  /** Advisory-lock key for the purge; a fixed number unique to this application. */
  static final long PURGE_LOCK_KEY = 7_412_001L;

  private static final Logger LOG = LoggerFactory.getLogger(JdbcPurgeLock.class);

  private final DataSource dataSource;

  /**
   * Creates the lock.
   *
   * @param dataSource the application database
   */
  public JdbcPurgeLock(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Optional<Lease> tryAcquire() {
    Connection connection = null;
    try {
      connection = dataSource.getConnection();
      if (!queryLock(connection, "SELECT pg_try_advisory_lock(?)")) {
        connection.close();
        return Optional.empty();
      }
      Connection held = connection;
      return Optional.of(() -> release(held));
    } catch (SQLException unreachable) {
      closeQuietly(connection);
      throw new IllegalStateException(
          "The database is unreachable; the purge lock was not taken.", unreachable);
    }
  }

  private static boolean queryLock(Connection connection, String sql) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, PURGE_LOCK_KEY);
      try (ResultSet result = statement.executeQuery()) {
        return result.next() && result.getBoolean(1);
      }
    }
  }

  private static void release(Connection held) {
    try {
      queryLock(held, "SELECT pg_advisory_unlock(?)");
    } catch (SQLException unlockFailed) {
      LOG.warn("purge lock release failed; the lock ends when its connection closes");
    } finally {
      closeQuietly(held);
    }
  }

  private static void closeQuietly(Connection connection) {
    if (connection == null) {
      return;
    }
    try {
      connection.close();
    } catch (SQLException closeFailed) {
      LOG.warn("closing a purge lock connection failed");
    }
  }
}
