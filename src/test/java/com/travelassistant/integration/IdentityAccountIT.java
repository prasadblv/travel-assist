package com.travelassistant.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import com.travelassistant.TravelAssistantApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Identity against a real PostgreSQL 15 container (U2): an Administrator creates accounts, the
 * duplicate and rule refusals write nothing, travellers are refused, and a password change replaces
 * the password while the token stays valid (US1.1, US1.4; BR1.12, BR1.20 to BR1.28). No mocks.
 */
@Testcontainers
@SpringBootTest(
    classes = TravelAssistantApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"dev", "test"})
class IdentityAccountIT {

  private static final String TRAVELLER_PASSWORD =
      TestSecrets.get("app.fixtures.traveller-password");
  private static final String ADMINISTRATOR_PASSWORD =
      TestSecrets.get("app.fixtures.administrator-password");
  private static final String WRONG_PASSWORD = TestSecrets.get("test.credentials.wrong-password");
  private static final String WEAK_PASSWORD = TestSecrets.get("test.credentials.weak-password");
  private static final String INITIAL_PASSWORD =
      TestSecrets.get("test.credentials.initial-password");
  private static final String REPLACEMENT_PASSWORD =
      TestSecrets.get("test.credentials.replacement-password");

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:15"));

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @LocalServerPort private int port;
  @Autowired private JdbcClient jdbc;

  @Test
  void anAdministratorCreatesATravellerWhoCanSignIn() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);

    SkeletonHttp.Result created =
        create(client, admin, "newcomer", "newcomer@example.test", INITIAL_PASSWORD, "TRAVELLER");

    assertThat(created.status()).isEqualTo(201);
    assertThat(created.body()).contains("\"username\":\"newcomer\"").doesNotContain("passwordHash");
    assertThat(client.signIn("newcomer", INITIAL_PASSWORD)).isNotBlank();
  }

  @Test
  void theStoredPasswordIsABcryptHashNeverThePlainText() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "hashed", "hashed@example.test", INITIAL_PASSWORD, "TRAVELLER");

    String stored =
        jdbc.sql("SELECT password_hash FROM app_user WHERE username = :username")
            .param("username", "hashed")
            .query(String.class)
            .single();

    assertThat(stored).startsWith("$2a$12$").isNotEqualTo(INITIAL_PASSWORD);
  }

  @Test
  void aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing() {
    SkeletonHttp client = new SkeletonHttp(port);
    String traveller = client.signIn("traveller", TRAVELLER_PASSWORD);

    SkeletonHttp.Result refused =
        create(client, traveller, "blocked", "blocked@example.test", INITIAL_PASSWORD, "TRAVELLER");

    assertThat(refused.status()).isEqualTo(403);
    assertThat(refused.body()).contains("\"code\":\"ROLE_REQUIRED\"");
    assertThat(countAccounts("blocked")).isZero();
  }

  @Test
  void aDuplicateUsernameIsRefusedNamingTheFieldAndNoSecondAccountIsWritten() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "dupuser", "first@example.test", INITIAL_PASSWORD, "TRAVELLER");

    SkeletonHttp.Result duplicate =
        create(client, admin, "dupuser", "second@example.test", INITIAL_PASSWORD, "TRAVELLER");

    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.body())
        .contains("\"code\":\"DUPLICATE\"")
        .contains("\"field\":\"username\"");
    assertThat(countAccounts("dupuser")).isEqualTo(1);
  }

  @Test
  void aDuplicateEmailIsRefusedNamingTheEmailField() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "emailfirst", "shared@example.test", INITIAL_PASSWORD, "TRAVELLER");

    SkeletonHttp.Result duplicate =
        create(client, admin, "emailsecond", "shared@example.test", INITIAL_PASSWORD, "TRAVELLER");

    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.body()).contains("\"field\":\"email\"");
    assertThat(countAccounts("emailsecond")).isZero();
  }

  @Test
  void aWeakInitialPasswordIsRefusedAndNothingIsWritten() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);

    SkeletonHttp.Result weak =
        create(client, admin, "weakone", "weak@example.test", WEAK_PASSWORD, "TRAVELLER");

    assertThat(weak.status()).isEqualTo(400);
    assertThat(weak.body())
        .contains("\"code\":\"PASSWORD_RULE\"")
        .contains("\"field\":\"initialPassword\"");
    assertThat(countAccounts("weakone")).isZero();
  }

  @Test
  void createWithoutATokenIsRefusedAsTokenMissing() {
    SkeletonHttp.Result result =
        new SkeletonHttp(port)
            .post(
                "/api/v1/admin/users",
                null,
                body("anon", "anon@example.test", INITIAL_PASSWORD, "TRAVELLER"));

    assertThat(result.status()).isEqualTo(401);
    assertThat(result.body()).contains("\"code\":\"TOKEN_MISSING\"");
  }

  @Test
  void theProfileReturnsTheCallersOwnAccount() {
    SkeletonHttp client = new SkeletonHttp(port);
    String traveller = client.signIn("traveller", TRAVELLER_PASSWORD);

    SkeletonHttp.Result profile = client.get("/api/v1/account", traveller);

    assertThat(profile.status()).isEqualTo(200);
    assertThat(profile.body())
        .contains("\"username\":\"traveller\"")
        .contains("\"role\":\"TRAVELLER\"");
  }

  @Test
  void aWrongCurrentPasswordChangesNothing() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "keeper", "keeper@example.test", INITIAL_PASSWORD, "TRAVELLER");
    String keeper = client.signIn("keeper", INITIAL_PASSWORD);

    SkeletonHttp.Result refused =
        client.put(
            "/api/v1/account/password",
            keeper,
            passwordChange(WRONG_PASSWORD, REPLACEMENT_PASSWORD));

    assertThat(refused.status()).isEqualTo(401);
    assertThat(refused.body()).contains("\"code\":\"CREDENTIALS_INVALID\"");
    assertThat(signInStatus(client, "keeper", INITIAL_PASSWORD)).isEqualTo(200);
  }

  @Test
  void aNewPasswordThatFailsTheRuleChangesNothing() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "strict", "strict@example.test", INITIAL_PASSWORD, "TRAVELLER");
    String strict = client.signIn("strict", INITIAL_PASSWORD);

    SkeletonHttp.Result refused =
        client.put(
            "/api/v1/account/password", strict, passwordChange(INITIAL_PASSWORD, WEAK_PASSWORD));

    assertThat(refused.status()).isEqualTo(400);
    assertThat(refused.body())
        .contains("\"code\":\"PASSWORD_RULE\"")
        .contains("\"field\":\"newPassword\"");
    assertThat(signInStatus(client, "strict", INITIAL_PASSWORD)).isEqualTo(200);
  }

  @Test
  void aPasswordChangeReplacesThePasswordAndTheExistingTokenStaysValid() {
    SkeletonHttp client = new SkeletonHttp(port);
    String admin = client.signIn("administrator", ADMINISTRATOR_PASSWORD);
    create(client, admin, "changer", "changer@example.test", INITIAL_PASSWORD, "TRAVELLER");
    String before = client.signIn("changer", INITIAL_PASSWORD);

    SkeletonHttp.Result changed =
        client.put(
            "/api/v1/account/password",
            before,
            passwordChange(INITIAL_PASSWORD, REPLACEMENT_PASSWORD));

    assertThat(changed.status()).isEqualTo(204);
    assertThat(signInStatus(client, "changer", INITIAL_PASSWORD)).isEqualTo(401);
    assertThat(signInStatus(client, "changer", REPLACEMENT_PASSWORD)).isEqualTo(200);
    assertThat(client.get("/api/v1/account", before).status()).isEqualTo(200);
  }

  private static SkeletonHttp.Result create(
      SkeletonHttp client,
      String token,
      String username,
      String email,
      String password,
      String role) {
    return client.post("/api/v1/admin/users", token, body(username, email, password, role));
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

  private static String passwordChange(String current, String next) {
    return "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
  }

  private int signInStatus(SkeletonHttp client, String username, String password) {
    return client
        .post(
            "/api/v1/login",
            null,
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}")
        .status();
  }

  private long countAccounts(String username) {
    return jdbc.sql("SELECT COUNT(*) FROM app_user WHERE username = :username")
        .param("username", username)
        .query(Long.class)
        .single();
  }
}
