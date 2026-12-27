package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-in (Workflow 1) and sign-out (Workflow 3). */
@RestController
@RequestMapping("/api/v1")
public class AuthController {

  private final UserStore users;
  private final PasswordEncoder passwordEncoder;
  private final TokenService tokens;
  private final String unknownUserHash;

  /**
   * Creates the controller.
   *
   * @param users the user store
   * @param passwordEncoder BCrypt encoder
   * @param tokens the token service
   */
  public AuthController(UserStore users, PasswordEncoder passwordEncoder, TokenService tokens) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.tokens = tokens;
    this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
  }

  /**
   * Checks the credentials and issues a 60-minute token (BR1.1, BR1.2, BR1.3).
   *
   * @param request the sign-in body
   * @param http the request, where the failure reason code is recorded for the log (O1.5)
   * @return the token
   * @throws ApiException 401 CREDENTIALS_INVALID when the username or password is wrong
   */
  @PostMapping("/login")
  public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    Optional<User> user = users.findByUsername(request.username());
    // Compare against a hash either way, so a missing user is not faster to refuse than a wrong
    // password.
    String storedHash = user.map(User::passwordHash).orElse(unknownUserHash);
    boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);
    if (user.isEmpty() || !passwordMatches) {
      http.setAttribute(AuthRequestAttributes.SIGN_IN_FAILURE_REASON, "CREDENTIALS_INVALID");
      throw new ApiException(
          HttpStatus.UNAUTHORIZED, "CREDENTIALS_INVALID", "The username or password is incorrect.");
    }
    IssuedToken issued = tokens.issue(user.get().userId(), user.get().role());
    return new TokenResponse(issued.token(), issued.expiresInSeconds());
  }

  /**
   * Ends the caller's token at once (BR1.7).
   *
   * @throws ApiException 401 when no valid token is presented
   */
  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout() {
    tokens.revoke(CurrentCaller.require());
  }
}
