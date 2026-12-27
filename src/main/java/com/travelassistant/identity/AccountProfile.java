package com.travelassistant.identity;

import java.util.UUID;

/**
 * The part of an account an account response may carry (contract C2, BR1.30). It never holds the
 * password or its hash.
 *
 * @param userId stable identifier
 * @param username sign-in name
 * @param email address
 * @param role TRAVELLER or ADMINISTRATOR
 */
public record AccountProfile(UUID userId, String username, String email, Role role) {

  /**
   * Builds the profile of a stored account, leaving out the password hash.
   *
   * @param user the stored account
   * @return the profile
   */
  public static AccountProfile of(User user) {
    return new AccountProfile(user.userId(), user.username(), user.email(), user.role());
  }
}
