package com.travelassistant.identity;

/**
 * An account to create. Normal account-creation paths check {@code rawPassword} against the
 * password rule; all paths hash it before anything is stored (BR1.14, BR1.1). It is never logged.
 *
 * @param username sign-in name
 * @param email address
 * @param rawPassword plain password as supplied; discarded after hashing
 * @param role account role
 */
public record NewUser(String username, String email, String rawPassword, Role role) {}
