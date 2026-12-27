package com.travelassistant.identity;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrator account creation (US1.1, FR1.1, contract C2). The body is validated first, then the
 * caller is checked for the Administrator role (BR1.20, BR1.22). Only an Administrator gets
 * through.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminUserController {

  private final AccountService accounts;
  private final AdministratorCheck administratorCheck;

  /**
   * Creates the controller.
   *
   * @param accounts the account service
   * @param administratorCheck the role check (C6)
   */
  public AdminUserController(AccountService accounts, AdministratorCheck administratorCheck) {
    this.accounts = accounts;
    this.administratorCheck = administratorCheck;
  }

  /**
   * Creates an account for a traveller or an administrator.
   *
   * @param request the new account
   * @return 201 with the stored account's profile, never its password
   * @throws com.travelassistant.shared.ApiException 403 ROLE_REQUIRED for a traveller; 400 for a
   *     field or the password rule; 409 DUPLICATE naming the duplicate field
   */
  @PostMapping("/users")
  @ResponseStatus(HttpStatus.CREATED)
  public AccountProfile createUser(@Valid @RequestBody CreateUserRequest request) {
    administratorCheck.requireAdministrator(CurrentCaller.require());
    return accounts.createAccount(request);
  }
}
