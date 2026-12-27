package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Account rules of U2: creating accounts (Administrator), reading the caller's profile, and
 * changing the caller's password. Every check runs before the write, so a refusal writes nothing
 * (BR1.28). Passwords are never logged or returned (BR1.30).
 */
@Service
public class AccountService {

  private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);

  private static final String TOKEN_INVALID_DETAIL =
      "The token is invalid, expired, or revoked. Sign in again.";

  private final UserStore users;
  private final PasswordEncoder passwordEncoder;

  /**
   * Creates the service.
   *
   * @param users the user store (U1)
   * @param passwordEncoder the BCrypt encoder (cost 12)
   */
  public AccountService(UserStore users, PasswordEncoder passwordEncoder) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
  }

  /**
   * Returns the caller's own profile.
   *
   * @param caller the signed-in caller
   * @return the profile
   * @throws ApiException 401 TOKEN_INVALID when the caller's account no longer exists (BR1.26)
   */
  public AccountProfile profile(Caller caller) {
    return AccountProfile.of(findAccount(caller));
  }

  /**
   * Creates an account. The password rule and the duplicate checks run before the write (BR1.21,
   * BR1.23). The Administrator role is checked by the caller (BR1.20).
   *
   * @param request the new account
   * @return the stored account's profile
   * @throws ApiException 400 PASSWORD_RULE naming initialPassword; 409 DUPLICATE naming username or
   *     email
   */
  public AccountProfile createAccount(CreateUserRequest request) {
    requireRule(request.initialPassword(), "initialPassword");
    if (users.findByUsername(request.username()).isPresent()) {
      throw duplicate("username");
    }
    if (users.findByEmail(request.email()).isPresent()) {
      throw duplicate("email");
    }
    User created =
        users.create(
            new NewUser(
                request.username(), request.email(), request.initialPassword(), request.role()));
    LOG.info("account created: role={}", created.role());
    return AccountProfile.of(created);
  }

  /**
   * Changes the caller's own password (AC1.4.3). The current password is checked first, then the
   * new password's rule (BR1.24, BR1.23). Tokens already issued stay valid (BR1.25).
   *
   * @param caller the signed-in caller, whose own account is changed (BR1.26)
   * @param request the current and new passwords
   * @throws ApiException 401 CREDENTIALS_INVALID naming currentPassword when the current password
   *     is wrong; 400 PASSWORD_RULE naming newPassword
   */
  public void changePassword(Caller caller, PasswordChangeRequest request) {
    User account = findAccount(caller);
    if (!passwordEncoder.matches(request.currentPassword(), account.passwordHash())) {
      throw new ApiException(
          HttpStatus.UNAUTHORIZED,
          "CREDENTIALS_INVALID",
          "The current password is incorrect.",
          "currentPassword");
    }
    requireRule(request.newPassword(), "newPassword");
    users.changePassword(account.userId(), request.newPassword());
    LOG.info("password changed: role={}", account.role());
  }

  private User findAccount(Caller caller) {
    return users
        .findById(caller.userId())
        .orElseThrow(
            () -> new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID", TOKEN_INVALID_DETAIL));
  }

  /** Runs the shared password rule and names the field it was applied to (BR1.23). */
  private static void requireRule(String password, String field) {
    try {
      PasswordRule.requireValid(password);
    } catch (ApiException rule) {
      throw new ApiException(rule.getStatus(), rule.getCode(), rule.getMessage(), field);
    }
  }

  private static ApiException duplicate(String field) {
    String detail =
        "username".equals(field)
            ? "That username is already in use."
            : "That email address is already in use.";
    return new ApiException(HttpStatus.CONFLICT, "DUPLICATE", detail, field);
  }
}
