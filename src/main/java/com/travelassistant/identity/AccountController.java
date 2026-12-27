package com.travelassistant.identity;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's own account: the profile for the Account view, and the password change (US1.4,
 * AC1.4.2, AC1.4.3). The account is always the caller's, taken from the token (BR1.26).
 */
@RestController
@RequestMapping("/api/v1/account")
public class AccountController {

  private final AccountService accounts;

  /**
   * Creates the controller.
   *
   * @param accounts the account service
   */
  public AccountController(AccountService accounts) {
    this.accounts = accounts;
  }

  /**
   * Returns the caller's profile.
   *
   * @return username, email, and role; never the password
   */
  @GetMapping
  public AccountProfile profile() {
    return accounts.profile(CurrentCaller.require());
  }

  /**
   * Changes the caller's password (BR1.24, BR1.23, BR1.25).
   *
   * @param request the current and new passwords
   * @throws com.travelassistant.shared.ApiException 401 CREDENTIALS_INVALID for a wrong current
   *     password; 400 PASSWORD_RULE for the new one
   */
  @PutMapping("/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(@Valid @RequestBody PasswordChangeRequest request) {
    accounts.changePassword(CurrentCaller.require(), request);
  }
}
