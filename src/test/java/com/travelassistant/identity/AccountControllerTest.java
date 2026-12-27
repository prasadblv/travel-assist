package com.travelassistant.identity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelassistant.TestSecrets;
import com.travelassistant.shared.GlobalExceptionHandler;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The caller's own profile and password change (US1.4; BR1.24 to BR1.28, BR1.13). */
class AccountControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
  private static final String CURRENT = TestSecrets.get("app.fixtures.traveller-password");
  private static final String WRONG = TestSecrets.get("test.credentials.wrong-password");
  private static final String REPLACEMENT =
      TestSecrets.get("test.credentials.replacement-password");
  private static final String WEAK = TestSecrets.get("test.credentials.weak-password");

  private UserStore users;
  private BCryptPasswordEncoder encoder;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    users = mock(UserStore.class);
    encoder = new BCryptPasswordEncoder(SecurityConfig.BCRYPT_COST);
    AccountController controller = new AccountController(new AccountService(users, encoder));
    mockMvc =
        MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    when(users.findById(USER_ID)).thenReturn(Optional.of(storedTraveller()));
    Caller caller =
        new Caller(USER_ID, Role.TRAVELLER, "token-id", NOW.plus(Duration.ofMinutes(60)));
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void profileShowsTheCallersUsernameAndRoleAndNoPassword() throws Exception {
    mockMvc
        .perform(get("/api/v1/account"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("traveller"))
        .andExpect(jsonPath("$.role").value("TRAVELLER"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
  }

  @Test
  void changePasswordReturns204AndStoresTheNewPassword() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/account/password")
                .contentType("application/json")
                .content(passwordBody(CURRENT, REPLACEMENT)))
        .andExpect(status().isNoContent());

    verify(users).changePassword(USER_ID, REPLACEMENT);
  }

  @Test
  void aWrongCurrentPasswordReturns401CredentialsInvalidNamingTheField() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/account/password")
                .contentType("application/json")
                .content(passwordBody(WRONG, REPLACEMENT)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("CREDENTIALS_INVALID"))
        .andExpect(jsonPath("$.field").value("currentPassword"));
    verify(users, never()).changePassword(any(), any());
  }

  @Test
  void aNewPasswordThatFailsTheRuleReturns400NamingTheField() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/account/password")
                .contentType("application/json")
                .content(passwordBody(CURRENT, WEAK)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PASSWORD_RULE"))
        .andExpect(jsonPath("$.field").value("newPassword"));
    verify(users, never()).changePassword(any(), any());
  }

  @Test
  void aMissingNewPasswordReturns400ValidationFailedNamingTheField() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/account/password")
                .contentType("application/json")
                .content("{\"currentPassword\":\"" + CURRENT + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.field").value("newPassword"));
  }

  @Test
  void aDatabaseOutageReturns503AndChangesNothing() throws Exception {
    when(users.findById(USER_ID))
        .thenThrow(new DataAccessResourceFailureException("database is unreachable"));

    mockMvc
        .perform(
            put("/api/v1/account/password")
                .contentType("application/json")
                .content(passwordBody(CURRENT, REPLACEMENT)))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"));
    verify(users, never()).changePassword(any(), any());
  }

  private User storedTraveller() {
    return new User(
        USER_ID,
        "traveller",
        "traveller@example.test",
        encoder.encode(CURRENT),
        Role.TRAVELLER,
        NOW);
  }

  private static String passwordBody(String current, String next) {
    return "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
  }
}
