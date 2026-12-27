package com.travelassistant.identity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Account creation by an Administrator (US1.1; BR1.20 to BR1.22, BR1.29, BR1.30). */
class AdminUserControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  private static final String INITIAL = TestSecrets.get("test.credentials.initial-password");
  private static final String WEAK = TestSecrets.get("test.credentials.weak-password");

  private UserStore users;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    users = mock(UserStore.class);
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(SecurityConfig.BCRYPT_COST);
    AccountService accounts = new AccountService(users, encoder);
    AdminUserController controller = new AdminUserController(accounts, new AdministratorCheck());
    mockMvc =
        MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    when(users.findByUsername(anyString())).thenReturn(Optional.empty());
    when(users.findByEmail(anyString())).thenReturn(Optional.empty());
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
    signedInAs(Role.ADMINISTRATOR);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void anAdministratorCreatesATravellerAndGets201WithoutThePassword() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "newcomer@example.test", INITIAL, "TRAVELLER")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.username").value("newcomer"))
        .andExpect(jsonPath("$.role").value("TRAVELLER"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist())
        .andExpect(jsonPath("$.password").doesNotExist());
  }

  @Test
  void aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing() throws Exception {
    signedInAs(Role.TRAVELLER);

    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "newcomer@example.test", INITIAL, "TRAVELLER")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ROLE_REQUIRED"));
    verify(users, never()).create(any());
  }

  @Test
  void anUnsignedCallerIsRefusedAsTokenMissing() throws Exception {
    SecurityContextHolder.clearContext();

    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "newcomer@example.test", INITIAL, "TRAVELLER")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
  }

  @Test
  void aMalformedEmailIsRefusedNamingTheEmailField() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "not-an-address", INITIAL, "TRAVELLER")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.field").value("email"));
  }

  @Test
  void aWeakInitialPasswordIsRefusedWithThePasswordRuleNamingTheField() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "newcomer@example.test", WEAK, "TRAVELLER")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PASSWORD_RULE"))
        .andExpect(jsonPath("$.field").value("initialPassword"));
    verify(users, never()).create(any());
  }

  @Test
  void anUnknownRoleIsRefusedAsValidationFailure() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("newcomer", "newcomer@example.test", INITIAL, "SUPERUSER")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    verify(users, never()).create(any());
  }

  @Test
  void aMissingRoleIsRefusedNamingTheRoleField() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(
                    "{\"username\":\"newcomer\",\"email\":\"newcomer@example.test\","
                        + "\"initialPassword\":\""
                        + INITIAL
                        + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.field").value("role"));
  }

  @Test
  void aDuplicateUsernameIsRefused409NamingTheUsername() throws Exception {
    when(users.findByUsername("traveller"))
        .thenReturn(
            Optional.of(
                new User(
                    UUID.randomUUID(),
                    "traveller",
                    "traveller@example.test",
                    "hash",
                    Role.TRAVELLER,
                    NOW)));

    mockMvc
        .perform(
            post("/api/v1/admin/users")
                .contentType("application/json")
                .content(body("traveller", "other@example.test", INITIAL, "TRAVELLER")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DUPLICATE"))
        .andExpect(jsonPath("$.field").value("username"));
    verify(users, never()).create(any());
  }

  private void signedInAs(Role role) {
    Caller caller = new Caller(ADMIN_ID, role, "token-" + role, NOW.plus(Duration.ofMinutes(60)));
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));
  }

  private static String body(String username, String email, String password, String role) {
    return "{\"username\":\""
        + username
        + "\",\"email\":\""
        + email
        + "\",\"initialPassword\":\""
        + password
        + "\",\"role\":\""
        + role
        + "\"}";
  }
}
