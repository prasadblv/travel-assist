package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.shared.ApiException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The administrator check for U4 (contract C6; BR1.20, A-7). */
class AdministratorCheckTest {

  private static final Instant EXPIRES = Instant.parse("2026-12-25T11:00:00Z");

  private final AdministratorCheck check = new AdministratorCheck();

  @Test
  void anAdministratorPasses() {
    Caller administrator = new Caller(UUID.randomUUID(), Role.ADMINISTRATOR, "t1", EXPIRES);

    assertThatCode(() -> check.requireAdministrator(administrator)).doesNotThrowAnyException();
  }

  @Test
  void aTravellerIsRefusedWith403RoleRequired() {
    Caller traveller = new Caller(UUID.randomUUID(), Role.TRAVELLER, "t2", EXPIRES);

    assertThatThrownBy(() -> check.requireAdministrator(traveller))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThatStatus(refusal, 403);
              org.assertj.core.api.Assertions.assertThat(refusal.getCode())
                  .isEqualTo("ROLE_REQUIRED");
            });
  }

  private static void assertThatStatus(ApiException refusal, int expected) {
    org.assertj.core.api.Assertions.assertThat(refusal.getStatus().value()).isEqualTo(expected);
  }
}
