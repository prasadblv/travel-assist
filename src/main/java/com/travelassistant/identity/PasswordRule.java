package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The password rule (BR1.14, S1.11): at least 12 characters, with at least one letter and one
 * digit. Shared by fixture accounts, the account creation in U2, and the password change in U2. The
 * message never echoes the password.
 */
public final class PasswordRule {

  /** Minimum length of a password. */
  public static final int MINIMUM_LENGTH = 12;

  private PasswordRule() {}

  /**
   * Refuses a password that does not meet the rule.
   *
   * @param password the candidate; a null value fails the rule
   * @throws ApiException 400 PASSWORD_RULE when the rule is not met
   */
  public static void requireValid(String password) {
    if (password == null || password.length() < MINIMUM_LENGTH) {
      throw violation("Password must be at least 12 characters.");
    }
    if (password.chars().noneMatch(Character::isLetter)) {
      throw violation("Password must include at least one letter.");
    }
    if (password.chars().noneMatch(Character::isDigit)) {
      throw violation("Password must include at least one digit.");
    }
  }

  private static ApiException violation(String detail) {
    return new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_RULE", detail, "password");
  }
}
