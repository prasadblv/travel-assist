package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The administrator check (contract C6, owned by U2, consumed by U4). A signed-in caller who is not
 * an Administrator is refused with 403 ROLE_REQUIRED (BR1.20, A-7). The check runs after the token
 * check, so an unsigned caller still gets 401.
 */
@Component
public class AdministratorCheck {

  /**
   * Refuses a caller who is not an Administrator.
   *
   * @param caller the signed-in caller
   * @throws ApiException 403 ROLE_REQUIRED when the caller is a Traveller
   */
  public void requireAdministrator(Caller caller) {
    if (caller.role() != Role.ADMINISTRATOR) {
      throw new ApiException(
          HttpStatus.FORBIDDEN, "ROLE_REQUIRED", "Only an administrator can do this.");
    }
  }
}
