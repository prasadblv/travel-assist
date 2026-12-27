package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.TestSecrets;
import com.travelassistant.identity.NewUser;
import com.travelassistant.identity.Role;
import com.travelassistant.identity.User;
import com.travelassistant.identity.UserStore;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Development fixture checks (BR1.10, BR1.14). The user store is the boundary mocked here. */
class StartupChecksTest {

  private static final String TRAVELLER_PASSWORD =
      TestSecrets.get("app.fixtures.traveller-password");
  private static final String ADMIN_PASSWORD =
      TestSecrets.get("app.fixtures.administrator-password");
  private static final String WEAK_PASSWORD = TestSecrets.get("test.credentials.weak-password");

  private UserStore users;

  @BeforeEach
  void setUp() {
    users = mock(UserStore.class);
    when(users.findByUsername(any())).thenReturn(Optional.empty());
  }

  @Test
  void createsBothFixtureAccountsWhenTheirUsernamesAreAbsent() {
    checks(TRAVELLER_PASSWORD, ADMIN_PASSWORD).ensureFixtures();

    ArgumentCaptor<NewUser> created = ArgumentCaptor.forClass(NewUser.class);
    verify(users, org.mockito.Mockito.times(2)).create(created.capture());
    assertThat(created.getAllValues())
        .extracting(NewUser::role)
        .containsExactly(Role.TRAVELLER, Role.ADMINISTRATOR);
    assertThat(created.getAllValues())
        .extracting(NewUser::rawPassword)
        .containsExactly(TRAVELLER_PASSWORD, ADMIN_PASSWORD);
  }

  @Test
  void leavesAnExistingFixtureAccountAlone() {
    when(users.findByUsername("traveller"))
        .thenReturn(
            Optional.of(
                new User(
                    UUID.randomUUID(),
                    "traveller",
                    "traveller@example.test",
                    "hash",
                    Role.TRAVELLER,
                    Instant.EPOCH)));

    checks(TRAVELLER_PASSWORD, ADMIN_PASSWORD).ensureFixtures();

    verify(users, org.mockito.Mockito.times(1)).create(any());
  }

  @Test
  void refusesToStartWhenTravellerPasswordIsMissing() {
    StartupChecks checks = checks("", ADMIN_PASSWORD);

    assertThatThrownBy(checks::ensureFixtures)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("TRAVELLER_PASSWORD");
    verify(users, never()).create(any());
  }

  @Test
  void refusesToStartWhenAdministratorPasswordFailsTheRuleAndNeverEchoesIt() {
    StartupChecks checks = checks(TRAVELLER_PASSWORD, WEAK_PASSWORD);

    assertThatThrownBy(checks::ensureFixtures)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ADMINISTRATOR_PASSWORD")
        .satisfies(failure -> assertThat(failure.getMessage()).doesNotContain(WEAK_PASSWORD));
    verify(users, never()).create(any());
  }

  private StartupChecks checks(String travellerPassword, String administratorPassword) {
    return new StartupChecks(
        users,
        "traveller",
        "traveller@example.test",
        travellerPassword,
        "administrator",
        "administrator@example.test",
        administratorPassword);
  }
}
