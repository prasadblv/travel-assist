package com.travelassistant.platform;

import com.travelassistant.identity.NewUser;
import com.travelassistant.identity.PasswordRule;
import com.travelassistant.identity.Role;
import com.travelassistant.identity.UserStore;
import com.travelassistant.shared.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Development-profile startup checks (BR1.10, BR1.14). Creates the TRAVELLER and ADMINISTRATOR
 * fixture accounts when their usernames are absent, with passwords from the environment. A missing
 * or weak fixture password stops the application before it serves anything. The signing-key check
 * is in the token service bean, which also stops startup (BR1.11). Passwords are never logged.
 */
@Component
@Profile("dev")
public class StartupChecks implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(StartupChecks.class);

  private final UserStore users;
  private final FixtureAccount traveller;
  private final FixtureAccount administrator;

  /**
   * Creates the checks from the fixture settings.
   *
   * @param users the user store
   * @param travellerUsername fixture traveller username
   * @param travellerEmail fixture traveller email
   * @param travellerPassword fixture traveller password from the environment
   * @param administratorUsername fixture administrator username
   * @param administratorEmail fixture administrator email
   * @param administratorPassword fixture administrator password from the environment
   */
  public StartupChecks(
      UserStore users,
      @Value("${app.fixtures.traveller-username:traveller}") String travellerUsername,
      @Value("${app.fixtures.traveller-email:traveller@example.test}") String travellerEmail,
      @Value("${app.fixtures.traveller-password:}") String travellerPassword,
      @Value("${app.fixtures.administrator-username:administrator}") String administratorUsername,
      @Value("${app.fixtures.administrator-email:administrator@example.test}")
          String administratorEmail,
      @Value("${app.fixtures.administrator-password:}") String administratorPassword) {
    this.users = users;
    this.traveller =
        new FixtureAccount(
            travellerUsername,
            travellerEmail,
            travellerPassword,
            Role.TRAVELLER,
            "TRAVELLER_PASSWORD");
    this.administrator =
        new FixtureAccount(
            administratorUsername,
            administratorEmail,
            administratorPassword,
            Role.ADMINISTRATOR,
            "ADMINISTRATOR_PASSWORD");
  }

  @Override
  public void run(ApplicationArguments args) {
    ensureFixtures();
  }

  /**
   * Checks both fixture passwords, then creates any fixture account that is missing.
   *
   * @throws IllegalStateException when a fixture password is missing or fails the password rule
   */
  public void ensureFixtures() {
    requireUsablePassword(traveller);
    requireUsablePassword(administrator);
    ensureAccount(traveller);
    ensureAccount(administrator);
  }

  private void requireUsablePassword(FixtureAccount account) {
    if (account.password() == null || account.password().isBlank()) {
      throw new IllegalStateException(
          account.environmentName()
              + " is required in the dev profile; the application will not start.");
    }
    try {
      PasswordRule.requireValid(account.password());
    } catch (ApiException weak) {
      throw new IllegalStateException(
          account.environmentName()
              + " does not meet the password rule (12 characters, a letter and a digit); "
              + "the application will not start.");
    }
  }

  private void ensureAccount(FixtureAccount account) {
    if (users.findByUsername(account.username()).isPresent()) {
      LOG.info("fixture account already present: role={}", account.role());
      return;
    }
    users.create(
        new NewUser(account.username(), account.email(), account.password(), account.role()));
    LOG.info("created fixture account: role={}", account.role());
  }

  private record FixtureAccount(
      String username, String email, String password, Role role, String environmentName) {}
}
