package com.travelassistant.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * The user store boundary (U1 owns it; U2 writes accounts through it). Implementations hash
 * passwords and apply the password rule before anything is stored (BR1.1, BR1.14, BR1.23).
 */
public interface UserStore {

  /**
   * Finds an account by its sign-in name.
   *
   * @param username the sign-in name
   * @return the account, or empty when no account has that name
   */
  Optional<User> findByUsername(String username);

  /**
   * Finds an account by its email address (U2, BR1.21).
   *
   * @param email the email address
   * @return the account, or empty when no account has that address
   */
  Optional<User> findByEmail(String email);

  /**
   * Finds an account by its identifier (U2, BR1.26).
   *
   * @param userId the account identifier from a token
   * @return the account, or empty when no account has that identifier
   */
  Optional<User> findById(UUID userId);

  /**
   * Stores a new account after the password rule passes and the password is hashed.
   *
   * @param newUser the account to create
   * @return the stored account
   * @throws com.travelassistant.shared.ApiException 400 PASSWORD_RULE when the password fails the
   *     rule, or 409 DUPLICATE naming the field when the username or email is already used
   */
  User create(NewUser newUser);

  /**
   * Replaces the stored hash of an account's password (U2, AC1.4.3). The password rule applies and
   * the old hash is replaced in one statement, so a refused change writes nothing (BR1.28). Tokens
   * already issued are not ended (BR1.25).
   *
   * @param userId the account whose password changes
   * @param rawPassword the new password as typed; never stored
   * @throws com.travelassistant.shared.ApiException 400 PASSWORD_RULE when the password fails the
   *     rule, or 401 TOKEN_INVALID when no account has that identifier
   */
  void changePassword(UUID userId, String rawPassword);
}
