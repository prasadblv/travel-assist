package com.travelassistant.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Creates the default accounts for local Compose runs only. */
@Component
@Profile("local")
public class LocalAccountSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(LocalAccountSeeder.class);

  private final JdbcUserStore users;
  private final NewUser administrator;
  private final NewUser traveller;

  public LocalAccountSeeder(
      JdbcUserStore users,
      @Value("${LOCAL_ADMIN_USERNAME}") String adminUsername,
      @Value("${LOCAL_ADMIN_EMAIL}") String adminEmail,
      @Value("${LOCAL_ADMIN_PASSWORD}") String adminPassword,
      @Value("${LOCAL_USER_USERNAME}") String userUsername,
      @Value("${LOCAL_USER_EMAIL}") String userEmail,
      @Value("${LOCAL_USER_PASSWORD}") String userPassword) {
    this.users = users;
    this.administrator = new NewUser(adminUsername, adminEmail, adminPassword, Role.ADMINISTRATOR);
    this.traveller = new NewUser(userUsername, userEmail, userPassword, Role.TRAVELLER);
  }

  @Override
  public void run(ApplicationArguments args) {
    createIfMissing(administrator);
    createIfMissing(traveller);
  }

  private void createIfMissing(NewUser account) {
    if (users.findByUsername(account.username()).isPresent()) {
      LOG.info(
          "local account already present: username={}, role={}",
          account.username(),
          account.role());
      return;
    }
    users.createLocalFixture(account);
    LOG.info("created local account: username={}, role={}", account.username(), account.role());
  }
}
