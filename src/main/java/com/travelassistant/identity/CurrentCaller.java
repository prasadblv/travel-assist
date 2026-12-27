package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Reads the caller of the current request from the security context. */
public final class CurrentCaller {

  private CurrentCaller() {}

  /**
   * Returns the caller of the current request.
   *
   * @return the caller
   * @throws ApiException 401 TOKEN_MISSING when no validated caller is present
   */
  public static Caller require() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof CallerAuthentication callerAuthentication) {
      return callerAuthentication.getPrincipal();
    }
    throw new ApiException(
        HttpStatus.UNAUTHORIZED, "TOKEN_MISSING", "Sign in to use this endpoint.");
  }
}
