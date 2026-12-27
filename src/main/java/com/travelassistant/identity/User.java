package com.travelassistant.identity;

import java.time.Instant;
import java.util.UUID;

/**
 * A traveller or administrator account. The password is held only as a BCrypt hash (BR1.1).
 *
 * @param userId stable identifier
 * @param username unique sign-in name
 * @param email unique address
 * @param passwordHash BCrypt hash; never the plain password
 * @param role TRAVELLER or ADMINISTRATOR
 * @param createdAt when the account was created
 */
public record User(
    UUID userId,
    String username,
    String email,
    String passwordHash,
    Role role,
    Instant createdAt) {}
