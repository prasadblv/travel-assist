package com.travelassistant.identity;

import jakarta.validation.constraints.NotBlank;

/**
 * Sign-in request body.
 *
 * @param username sign-in name
 * @param password plain password, checked against the stored hash and never logged
 */
public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
