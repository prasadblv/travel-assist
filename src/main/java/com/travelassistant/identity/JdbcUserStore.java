package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

/** PostgreSQL implementation of {@link UserStore} over the {@code app_user} table. */
@Repository
public class JdbcUserStore implements UserStore {

  /** Unique constraint on the email column (V1__skeleton.sql); names the duplicate field. */
  static final String EMAIL_CONSTRAINT = "app_user_email_key";

  private static final String SELECT_COLUMNS =
      "SELECT user_id, username, email, password_hash, role, created_at FROM app_user ";

  private static final RowMapper<User> USER_ROW =
      (rs, rowNum) ->
          new User(
              rs.getObject("user_id", UUID.class),
              rs.getString("username"),
              rs.getString("email"),
              rs.getString("password_hash"),
              Role.valueOf(rs.getString("role")),
              rs.getTimestamp("created_at").toInstant());

  private final JdbcClient jdbc;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  /**
   * Creates the store.
   *
   * @param jdbc the application database client
   * @param passwordEncoder BCrypt encoder (cost 12)
   * @param clock source of creation time
   */
  public JdbcUserStore(JdbcClient jdbc, PasswordEncoder passwordEncoder, Clock clock) {
    this.jdbc = jdbc;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
  }

  @Override
  public Optional<User> findByUsername(String username) {
    return jdbc.sql(SELECT_COLUMNS + "WHERE username = :username")
        .param("username", username)
        .query(USER_ROW)
        .optional();
  }

  @Override
  public Optional<User> findByEmail(String email) {
    return jdbc.sql(SELECT_COLUMNS + "WHERE email = :email")
        .param("email", email)
        .query(USER_ROW)
        .optional();
  }

  @Override
  public Optional<User> findById(UUID userId) {
    return jdbc.sql(SELECT_COLUMNS + "WHERE user_id = :userId")
        .param("userId", userId)
        .query(USER_ROW)
        .optional();
  }

  @Override
  public User create(NewUser newUser) {
    return create(newUser, true);
  }

  /** Bypasses the interactive strength rule for fixed local-only fixture accounts. */
  User createLocalFixture(NewUser newUser) {
    return create(newUser, false);
  }

  private User create(NewUser newUser, boolean enforcePasswordRule) {
    if (enforcePasswordRule) {
      PasswordRule.requireValid(newUser.rawPassword());
    }
    String passwordHash = passwordEncoder.encode(newUser.rawPassword());
    UUID userId = UUID.randomUUID();
    Instant createdAt = clock.instant();
    try {
      jdbc.sql(
              "INSERT INTO app_user (user_id, username, email, password_hash, role, created_at) "
                  + "VALUES (:userId, :username, :email, :passwordHash, :role, :createdAt)")
          .param("userId", userId)
          .param("username", newUser.username())
          .param("email", newUser.email())
          .param("passwordHash", passwordHash)
          .param("role", newUser.role().name())
          .param("createdAt", Timestamp.from(createdAt))
          .update();
    } catch (DuplicateKeyException duplicate) {
      throw duplicateRefusal(duplicate);
    }
    return new User(
        userId, newUser.username(), newUser.email(), passwordHash, newUser.role(), createdAt);
  }

  @Override
  public void changePassword(UUID userId, String rawPassword) {
    PasswordRule.requireValid(rawPassword);
    String passwordHash = passwordEncoder.encode(rawPassword);
    int updated =
        jdbc.sql("UPDATE app_user SET password_hash = :passwordHash WHERE user_id = :userId")
            .param("passwordHash", passwordHash)
            .param("userId", userId)
            .update();
    if (updated == 0) {
      throw new ApiException(
          HttpStatus.UNAUTHORIZED,
          "TOKEN_INVALID",
          "The token is invalid, expired, or revoked. Sign in again.");
    }
  }

  /**
   * Names the duplicate field from the violated constraint. The email constraint is named; any
   * other duplicate is the username (the only other unique column).
   */
  private static ApiException duplicateRefusal(DuplicateKeyException duplicate) {
    String cause = String.valueOf(duplicate.getMostSpecificCause().getMessage());
    if (cause.contains(EMAIL_CONSTRAINT)) {
      return new ApiException(
          HttpStatus.CONFLICT, "DUPLICATE", "That email address is already in use.", "email");
    }
    return new ApiException(
        HttpStatus.CONFLICT, "DUPLICATE", "That username is already in use.", "username");
  }
}
