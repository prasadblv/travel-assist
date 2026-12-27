package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.TestSecrets;
import com.travelassistant.shared.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Account rules of U2 (BR1.20 to BR1.26, BR1.28, BR1.30). The user store is mocked at its boundary;
 * the encoder is the production BCrypt at cost 12.
 */
class AccountServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000077");
  private static final String CURRENT = TestSecrets.get("app.fixtures.traveller-password");
  private static final String WRONG = TestSecrets.get("test.credentials.wrong-password");
  private static final String REPLACEMENT =
      TestSecrets.get("test.credentials.replacement-password");
  private static final String INITIAL = TestSecrets.get("test.credentials.initial-password");
  private static final String WEAK = TestSecrets.get("test.credentials.weak-password");

  private UserStore users;
  private BCryptPasswordEncoder encoder;
  private AccountService service;
  private Caller traveller;

  @BeforeEach
  void setUp() {
    users = mock(UserStore.class);
    encoder = new BCryptPasswordEncoder(SecurityConfig.BCRYPT_COST);
    service = new AccountService(users, encoder);
    traveller = new Caller(USER_ID, Role.TRAVELLER, "token-id", NOW.plus(Duration.ofMinutes(60)));
  }

  @Test
  void profileReturnsTheCallersOwnAccount() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    AccountProfile profile = service.profile(traveller);

    assertThat(profile)
        .isEqualTo(
            new AccountProfile(USER_ID, "traveller", "traveller@example.test", Role.TRAVELLER));
  }

  @Test
  void profileForAnAccountThatNoLongerExistsIsRefusedAsTokenInvalid() {
    when(users.findById(USER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.profile(traveller))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus().value()).isEqualTo(401);
              assertThat(refusal.getCode()).isEqualTo("TOKEN_INVALID");
            });
  }

  @Test
  void createAccountStoresTheAccountAndReturnsItsProfileWithoutThePassword() {
    when(users.findByUsername("newcomer")).thenReturn(Optional.empty());
    when(users.findByEmail("newcomer@example.test")).thenReturn(Optional.empty());
    when(users.create(any(NewUser.class)))
        .thenAnswer(
            call -> {
              NewUser input = call.getArgument(0);
              return new User(
                  UUID.randomUUID(),
                  input.username(),
                  input.email(),
                  encoder.encode(input.rawPassword()),
                  input.role(),
                  NOW);
            });

    AccountProfile created =
        service.createAccount(
            new CreateUserRequest(
                "newcomer", "newcomer@example.test", INITIAL, Role.ADMINISTRATOR));

    assertThat(created.username()).isEqualTo("newcomer");
    assertThat(created.role()).isEqualTo(Role.ADMINISTRATOR);
    assertThat(created.toString()).doesNotContain(INITIAL);
  }

  @Test
  void createAccountRefusesADuplicateUsernameAndWritesNothing() {
    when(users.findByUsername("traveller")).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    assertThatThrownBy(
            () ->
                service.createAccount(
                    new CreateUserRequest(
                        "traveller", "other@example.test", INITIAL, Role.TRAVELLER)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus().value()).isEqualTo(409);
              assertThat(refusal.getCode()).isEqualTo("DUPLICATE");
              assertThat(refusal.getField()).isEqualTo("username");
            });
    verify(users, never()).create(any());
  }

  @Test
  void createAccountRefusesADuplicateEmailAndWritesNothing() {
    when(users.findByUsername("newcomer")).thenReturn(Optional.empty());
    when(users.findByEmail("traveller@example.test"))
        .thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    assertThatThrownBy(
            () ->
                service.createAccount(
                    new CreateUserRequest(
                        "newcomer", "traveller@example.test", INITIAL, Role.TRAVELLER)))
        .isInstanceOfSatisfying(
            ApiException.class, refusal -> assertThat(refusal.getField()).isEqualTo("email"));
    verify(users, never()).create(any());
  }

  @Test
  void createAccountRefusesAWeakInitialPasswordNamingTheField() {
    assertThatThrownBy(
            () ->
                service.createAccount(
                    new CreateUserRequest(
                        "newcomer", "newcomer@example.test", WEAK, Role.TRAVELLER)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo("PASSWORD_RULE");
              assertThat(refusal.getField()).isEqualTo("initialPassword");
            });
    verify(users, never()).create(any());
  }

  @Test
  void createAccountLetsAStoreDuplicateFromARaceReachTheCallerAsDuplicate() {
    when(users.findByUsername("newcomer")).thenReturn(Optional.empty());
    when(users.findByEmail("newcomer@example.test")).thenReturn(Optional.empty());
    when(users.create(any(NewUser.class)))
        .thenThrow(
            new ApiException(
                org.springframework.http.HttpStatus.CONFLICT,
                "DUPLICATE",
                "That email address is already in use.",
                "email"));

    assertThatThrownBy(
            () ->
                service.createAccount(
                    new CreateUserRequest(
                        "newcomer", "newcomer@example.test", INITIAL, Role.TRAVELLER)))
        .isInstanceOfSatisfying(
            ApiException.class, refusal -> assertThat(refusal.getField()).isEqualTo("email"));
  }

  @Test
  void changePasswordStoresTheNewPasswordWhenTheCurrentOneMatches() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    service.changePassword(traveller, new PasswordChangeRequest(CURRENT, REPLACEMENT));

    verify(users).changePassword(USER_ID, REPLACEMENT);
  }

  @Test
  void changePasswordRefusesAWrongCurrentPasswordAndWritesNothing() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    assertThatThrownBy(
            () -> service.changePassword(traveller, new PasswordChangeRequest(WRONG, REPLACEMENT)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus().value()).isEqualTo(401);
              assertThat(refusal.getCode()).isEqualTo("CREDENTIALS_INVALID");
              assertThat(refusal.getField()).isEqualTo("currentPassword");
            });
    verify(users, never()).changePassword(any(), any());
  }

  @Test
  void changePasswordChecksTheCurrentPasswordBeforeTheNewPasswordRule() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    assertThatThrownBy(
            () -> service.changePassword(traveller, new PasswordChangeRequest(WRONG, WEAK)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> assertThat(refusal.getCode()).isEqualTo("CREDENTIALS_INVALID"));
  }

  @Test
  void changePasswordRefusesANewPasswordThatFailsTheRuleNamingTheField() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedUser(Role.TRAVELLER)));

    assertThatThrownBy(
            () -> service.changePassword(traveller, new PasswordChangeRequest(CURRENT, WEAK)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo("PASSWORD_RULE");
              assertThat(refusal.getField()).isEqualTo("newPassword");
            });
    verify(users, never()).changePassword(any(), any());
  }

  @Test
  void changePasswordForAMissingAccountIsRefusedAsTokenInvalid() {
    when(users.findById(USER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                service.changePassword(traveller, new PasswordChangeRequest(CURRENT, REPLACEMENT)))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> assertThat(refusal.getCode()).isEqualTo("TOKEN_INVALID"));
    verify(users, never()).changePassword(any(), any());
  }

  private User storedUser(Role role) {
    return new User(
        USER_ID, "traveller", "traveller@example.test", encoder.encode(CURRENT), role, NOW);
  }
}
