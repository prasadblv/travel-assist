package com.travelassistant.identity;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of {@code PUT /api/v1/account/password} (BR1.24, BR1.23). Both passwords are used once and
 * never stored or logged (BR1.30). The account is the caller's, taken from the token (BR1.26).
 *
 * @param currentPassword the password the account has now
 * @param newPassword the password to set, which must pass the password rule
 */
public record PasswordChangeRequest(
    @NotBlank String currentPassword, @NotBlank String newPassword) {}
