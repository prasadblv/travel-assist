package com.travelassistant.identity;

import java.time.Instant;
import java.util.UUID;

/**
 * The identity read from a valid token (contract C5). Built per request; never stored.
 *
 * @param userId the signed-in user
 * @param role the user's role
 * @param tokenId the token's {@code jti}, needed to revoke it at sign-out
 * @param tokenExpiresAt when the token expires, needed to record its revocation
 */
public record Caller(UUID userId, Role role, String tokenId, Instant tokenExpiresAt) {}
