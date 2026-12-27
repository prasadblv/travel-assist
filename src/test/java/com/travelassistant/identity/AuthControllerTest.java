package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelassistant.TestSecrets;
import com.travelassistant.shared.GlobalExceptionHandler;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Sign-in and sign-out (Workflow 1, Workflow 3; BR1.1, BR1.3, BR1.7). */
class AuthControllerTest {

  private static final String KEY = "unit-test-signing-key-with-at-least-32-bytes";
  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final String PASSWORD = TestSecrets.get("app.fixtures.traveller-password");
  private static final String WRONG_PASSWORD = TestSecrets.get("test.credentials.wrong-password");
  private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

  private UserStore users;
  private TokenRevocationStore revocations;
  private BCryptPasswordEncoder encoder;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    users = mock(UserStore.class);
    revocations = mock(TokenRevocationStore.class);
    encoder = new BCryptPasswordEncoder(12);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    TokenService tokens = new TokenService(KEY, revocations, clock);
    AuthController controller = new AuthController(users, encoder, tokens);
    mockMvc =
        MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    when(users.findByUsername("traveller"))
        .thenReturn(
            Optional.of(
                new User(
                    USER_ID,
                    "traveller",
                    "traveller@example.test",
                    encoder.encode(PASSWORD),
                    Role.TRAVELLER,
                    NOW)));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void correctPasswordReturnsTokenValidForSixtyMinutes() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/login")
                .contentType("application/json")
                .content(login("traveller", PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.expiresInSeconds").value(3600));
  }

  @Test
  void wrongPasswordIsRefusedWithoutSayingWhichPartWasWrong() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/login")
                .contentType("application/json")
                .content(login("traveller", WRONG_PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("CREDENTIALS_INVALID"))
        .andExpect(jsonPath("$.detail").value("The username or password is incorrect."));
  }

  @Test
  void repeatedWrongPasswordsDoNotLockTheAccount() throws Exception {
    for (int attempt = 0; attempt < 6; attempt++) {
      mockMvc
          .perform(
              post("/api/v1/login")
                  .contentType("application/json")
                  .content(login("traveller", WRONG_PASSWORD)))
          .andExpect(status().isUnauthorized());
    }

    mockMvc
        .perform(
            post("/api/v1/login")
                .contentType("application/json")
                .content(login("traveller", PASSWORD)))
        .andExpect(status().isOk());
  }

  @Test
  void unknownUserGetsTheSameRefusalAsAWrongPassword() throws Exception {
    when(users.findByUsername(anyString())).thenReturn(Optional.empty());

    mockMvc
        .perform(
            post("/api/v1/login")
                .contentType("application/json")
                .content(login("nobody", PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("CREDENTIALS_INVALID"))
        .andExpect(jsonPath("$.detail").value("The username or password is incorrect."));
  }

  @Test
  void failedSignInRecordsReasonCodeForTheRequestLog() throws Exception {
    var result =
        mockMvc
            .perform(
                post("/api/v1/login")
                    .contentType("application/json")
                    .content(login("traveller", WRONG_PASSWORD)))
            .andReturn();

    assertThat(result.getRequest().getAttribute(AuthRequestAttributes.SIGN_IN_FAILURE_REASON))
        .isEqualTo("CREDENTIALS_INVALID");
  }

  @Test
  void blankCredentialsAreRefusedAsValidationFailure() throws Exception {
    mockMvc
        .perform(post("/api/v1/login").contentType("application/json").content(login("", "")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void logoutRevokesTheCallerTokenAndReturnsNoContent() throws Exception {
    Caller caller =
        new Caller(USER_ID, Role.TRAVELLER, "token-to-end", NOW.plus(Duration.ofMinutes(60)));
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));

    mockMvc.perform(post("/api/v1/logout")).andExpect(status().isNoContent());

    verify(revocations).revoke(org.mockito.ArgumentMatchers.eq("token-to-end"), any(), any());
  }

  @Test
  void logoutWithoutACallerIsRefused() throws Exception {
    mockMvc
        .perform(post("/api/v1/logout"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
  }

  private static String login(String username, String password) {
    return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
  }
}
