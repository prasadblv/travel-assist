package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The authentication that carries a validated caller into the request (BR1.6). */
class CallerAuthenticationTest {

  private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

  @Test
  void exposesTheCallerAsPrincipalWithTheRoleAsAuthorityAndTheUserIdAsName() {
    Caller caller = new Caller(USER_ID, Role.ADMINISTRATOR, "token-id", Instant.EPOCH);

    CallerAuthentication authentication = new CallerAuthentication(caller);

    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getPrincipal()).isEqualTo(caller);
    assertThat(authentication.getName()).isEqualTo(USER_ID.toString());
    assertThat(authentication.getAuthorities())
        .extracting(Object::toString)
        .containsExactly("ROLE_ADMINISTRATOR");
    assertThat(authentication.getCredentials()).isNull();
  }
}
