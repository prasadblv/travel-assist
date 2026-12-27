package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.TestSecrets;
import com.travelassistant.shared.ApiException;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The user store over the {@code app_user} table, with the JDBC client mocked at the store
 * boundary. Real SQL is covered by the integration tests against PostgreSQL.
 */
class JdbcUserStoreTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final String VALID_PASSWORD = TestSecrets.get("app.fixtures.traveller-password");
  private static final String HASH = "$2a$12$hash-from-the-encoder";
  private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

  private JdbcClient jdbc;
  private JdbcClient.StatementSpec statement;
  private PasswordEncoder encoder;
  private JdbcUserStore store;

  @BeforeEach
  void setUp() {
    jdbc = mock(JdbcClient.class);
    statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
    when(jdbc.sql(anyString())).thenReturn(statement);
    encoder = mock(PasswordEncoder.class);
    when(encoder.encode(VALID_PASSWORD)).thenReturn(HASH);
    store = new JdbcUserStore(jdbc, encoder, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void findByUsernameMapsTheRowToAUser() throws Exception {
    stubQueryResult(Optional.of(storedUser()));

    Optional<User> found = store.findByUsername("traveller");

    assertThat(found).isPresent();
    assertThat(found.get().username()).isEqualTo("traveller");
    verify(statement).param("username", "traveller");

    User mapped = capturedRowMapper().mapRow(mockRow(), 0);
    assertThat(mapped.userId()).isEqualTo(USER_ID);
    assertThat(mapped.role()).isEqualTo(Role.TRAVELLER);
    assertThat(mapped.createdAt()).isEqualTo(NOW);
  }

  @Test
  void findByUsernameReturnsEmptyWhenNoRowMatches() {
    stubQueryResult(Optional.empty());

    assertThat(store.findByUsername("nobody")).isEmpty();
  }

  @Test
  void createStoresOnlyTheBcryptHashNeverThePlainPassword() {
    User created =
        store.create(
            new NewUser("traveller", "traveller@example.test", VALID_PASSWORD, Role.TRAVELLER));

    verify(statement).param("passwordHash", HASH);
    verify(statement, never()).param("passwordHash", VALID_PASSWORD);
    assertThat(created.passwordHash()).isEqualTo(HASH);
  }

  @Test
  void createWritesTheRoleAndTheClockTime() {
    store.create(new NewUser("admin", "admin@example.test", VALID_PASSWORD, Role.ADMINISTRATOR));

    verify(statement).param("role", "ADMINISTRATOR");
    verify(statement).param("createdAt", Timestamp.from(NOW));
    verify(statement).update();
  }

  @Test
  void createRefusesAWeakPasswordBeforeAnythingIsWritten() {
    NewUser weak = new NewUser("traveller", "traveller@example.test", "short1", Role.TRAVELLER);

    assertThatThrownBy(() -> store.create(weak)).isInstanceOf(ApiException.class);
    verify(jdbc, never()).sql(anyString());
  }

  @Test
  void createLocalFixtureHashesTheLocalOnlyDefaultPassword() {
    when(encoder.encode("password")).thenReturn(HASH);
    NewUser localAdmin =
        new NewUser("admin", "admin@localhost.test", "password", Role.ADMINISTRATOR);

    User created = store.createLocalFixture(localAdmin);

    assertThat(created.passwordHash()).isEqualTo(HASH);
    verify(statement).param("passwordHash", HASH);
    verify(statement, never()).param("passwordHash", "password");
    verify(statement).param("role", "ADMINISTRATOR");
  }

  @Test
  void createReportsADuplicateUsernameOrEmailAsConflict() {
    doThrow(new DuplicateKeyException("app_user_username_key")).when(statement).update();
    NewUser duplicate =
        new NewUser("traveller", "traveller@example.test", VALID_PASSWORD, Role.TRAVELLER);

    assertThatThrownBy(() -> store.create(duplicate))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus().value()).isEqualTo(409);
              assertThat(refusal.getCode()).isEqualTo("DUPLICATE");
            });
  }

  @Test
  void findByEmailPassesTheAddressAndReturnsTheAccount() {
    stubQueryResult(Optional.of(storedUser()));

    assertThat(store.findByEmail("traveller@example.test")).isPresent();
    verify(statement).param("email", "traveller@example.test");
  }

  @Test
  void findByIdPassesTheIdentifierAndReturnsEmptyWhenNoRowMatches() {
    stubQueryResult(Optional.empty());

    assertThat(store.findById(USER_ID)).isEmpty();
    verify(statement).param("userId", USER_ID);
  }

  @Test
  void changePasswordStoresOnlyTheNewHashNeverThePlainPassword() {
    String newPassword = TestSecrets.get("test.credentials.replacement-password");
    String newHash = "$2a$12$hash-of-the-replacement";
    PasswordEncoder encoder = mock(PasswordEncoder.class);
    when(encoder.encode(newPassword)).thenReturn(newHash);
    JdbcUserStore changing = new JdbcUserStore(jdbc, encoder, Clock.fixed(NOW, ZoneOffset.UTC));
    when(statement.update()).thenReturn(1);

    changing.changePassword(USER_ID, newPassword);

    verify(statement).param("passwordHash", newHash);
    verify(statement).param("userId", USER_ID);
    verify(statement, never()).param("passwordHash", newPassword);
  }

  @Test
  void changePasswordRefusesAWeakPasswordBeforeAnythingIsWritten() {
    assertThatThrownBy(() -> store.changePassword(USER_ID, "short1"))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> assertThat(refusal.getCode()).isEqualTo("PASSWORD_RULE"));
    verify(jdbc, never()).sql(anyString());
  }

  @Test
  void changePasswordForAMissingAccountIsRefusedAsTokenInvalid() {
    when(statement.update()).thenReturn(0);

    assertThatThrownBy(() -> store.changePassword(USER_ID, VALID_PASSWORD))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus().value()).isEqualTo(401);
              assertThat(refusal.getCode()).isEqualTo("TOKEN_INVALID");
            });
  }

  @Test
  void createNamesTheEmailFieldWhenTheEmailConstraintIsViolated() {
    doThrow(
            new DuplicateKeyException(
                "insert failed",
                new RuntimeException(
                    "duplicate key value violates unique constraint \"app_user_email_key\"")))
        .when(statement)
        .update();
    NewUser duplicate =
        new NewUser("another", "traveller@example.test", VALID_PASSWORD, Role.TRAVELLER);

    assertThatThrownBy(() -> store.create(duplicate))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo("DUPLICATE");
              assertThat(refusal.getField()).isEqualTo("email");
            });
  }

  @Test
  void createNamesTheUsernameFieldWhenTheUsernameConstraintIsViolated() {
    doThrow(new DuplicateKeyException("app_user_username_key")).when(statement).update();
    NewUser duplicate =
        new NewUser("traveller", "other@example.test", VALID_PASSWORD, Role.TRAVELLER);

    assertThatThrownBy(() -> store.create(duplicate))
        .isInstanceOfSatisfying(
            ApiException.class, refusal -> assertThat(refusal.getField()).isEqualTo("username"));
  }

  @SuppressWarnings("unchecked")
  private void stubQueryResult(Optional<User> result) {
    JdbcClient.MappedQuerySpec<User> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.optional()).thenReturn(result);
    doReturn(mapped).when(statement).query(any(RowMapper.class));
  }

  @SuppressWarnings("unchecked")
  private RowMapper<User> capturedRowMapper() {
    ArgumentCaptor<RowMapper<User>> captor = ArgumentCaptor.forClass(RowMapper.class);
    verify(statement).query(captor.capture());
    return captor.getValue();
  }

  private static ResultSet mockRow() throws Exception {
    ResultSet row = mock(ResultSet.class);
    when(row.getObject("user_id", UUID.class)).thenReturn(USER_ID);
    when(row.getString("username")).thenReturn("traveller");
    when(row.getString("email")).thenReturn("traveller@example.test");
    when(row.getString("password_hash")).thenReturn(HASH);
    when(row.getString("role")).thenReturn("TRAVELLER");
    when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(NOW));
    return row;
  }

  private static User storedUser() {
    return new User(USER_ID, "traveller", "traveller@example.test", HASH, Role.TRAVELLER, NOW);
  }
}
