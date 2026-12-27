package com.travelassistant.identity;

/**
 * A token issued at sign-in.
 *
 * @param token the serialized signed token
 * @param expiresInSeconds lifetime from issue time (3600 for the 60-minute token, BR1.2)
 */
public record IssuedToken(String token, long expiresInSeconds) {}
