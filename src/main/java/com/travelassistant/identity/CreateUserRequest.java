package com.travelassistant.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/admin/users} (BR1.22). The initial password is checked against the
 * password rule and hashed; it is never returned or logged (BR1.30).
 *
 * @param username sign-in name, at most 64 characters
 * @param email address, at most 254 characters
 * @param initialPassword the first password of the account, as typed
 * @param role TRAVELLER or ADMINISTRATOR
 */
public record CreateUserRequest(
    @NotBlank @Size(max = 64) String username,
    @NotBlank @Email @Size(max = 254) String email,
    @NotBlank String initialPassword,
    @NotNull Role role) {}
