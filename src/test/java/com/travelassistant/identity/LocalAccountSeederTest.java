package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Profile;

class LocalAccountSeederTest {

  private JdbcUserStore users;
  private LocalAccountSeeder seeder;

  @BeforeEach
  void setUp() {
    users = mock(JdbcUserStore.class);
    seeder =
        new LocalAccountSeeder(
            users,
            "admin",
            "admin@localhost.test",
            "password",
            "blv",
            "blv@localhost.test",
            "password");
  }

  @Test
  void seedsAdminAndTravellerWithLocalCredentialsAndRoles() {
    when(users.findByUsername("admin")).thenReturn(Optional.empty());
    when(users.findByUsername("blv")).thenReturn(Optional.empty());

    seeder.run(mock(ApplicationArguments.class));

    org.mockito.ArgumentCaptor<NewUser> accounts =
        org.mockito.ArgumentCaptor.forClass(NewUser.class);
    verify(users, org.mockito.Mockito.times(2)).createLocalFixture(accounts.capture());
    List<NewUser> created = accounts.getAllValues();
    assertThat(created).extracting(NewUser::username).containsExactly("admin", "blv");
    assertThat(created).extracting(NewUser::rawPassword).containsExactly("password", "password");
    assertThat(created)
        .extracting(NewUser::role)
        .containsExactly(Role.ADMINISTRATOR, Role.TRAVELLER);
    assertThat(created)
        .extracting(NewUser::email)
        .containsExactly("admin@localhost.test", "blv@localhost.test");
  }

  @Test
  void doesNotResetAccountsThatAlreadyExist() {
    when(users.findByUsername("admin"))
        .thenReturn(
            Optional.of(
                new User(
                    UUID.randomUUID(),
                    "admin",
                    "admin@localhost.test",
                    "existing-hash",
                    Role.ADMINISTRATOR,
                    Instant.EPOCH)));
    when(users.findByUsername("blv"))
        .thenReturn(
            Optional.of(
                new User(
                    UUID.randomUUID(),
                    "blv",
                    "blv@localhost.test",
                    "existing-hash",
                    Role.TRAVELLER,
                    Instant.EPOCH)));

    seeder.run(mock(ApplicationArguments.class));

    verify(users, never()).createLocalFixture(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void isNotRegisteredWithTheProductionProfile() {
    try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
      context.getEnvironment().setActiveProfiles("prod");
      context.register(LocalAccountSeeder.class);
      context.refresh();

      assertThat(context.getBeansOfType(LocalAccountSeeder.class)).isEmpty();
    }
    assertThat(LocalAccountSeeder.class.getAnnotation(Profile.class).value())
        .containsExactly("local");
  }
}
