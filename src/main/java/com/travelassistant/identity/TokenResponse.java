package com.travelassistant.identity;

/**
 * Sign-in response body (contract TokenResponse).
 *
 * @param token the signed token, to be sent as a Bearer header
 * @param expiresInSeconds lifetime from issue time
 */
public record TokenResponse(String token, long expiresInSeconds) {}
