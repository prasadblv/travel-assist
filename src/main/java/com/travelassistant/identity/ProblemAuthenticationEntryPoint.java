package com.travelassistant.identity;

import com.travelassistant.shared.ProblemResponses;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers a request that needs a caller and has none. A presented but refused token gives
 * TOKEN_INVALID; no token at all gives TOKEN_MISSING (BR1.4, BR1.5).
 */
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final JsonMapper mapper;

  /**
   * Creates the entry point.
   *
   * @param mapper writes the Problem Details body
   */
  public ProblemAuthenticationEntryPoint(JsonMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException failure)
      throws IOException {
    Object refusal = request.getAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE);
    response.setHeader("WWW-Authenticate", "Bearer");
    if (refusal != null) {
      ProblemResponses.write(
          response,
          mapper,
          HttpStatus.UNAUTHORIZED,
          "TOKEN_INVALID",
          "The token is invalid, expired, or revoked. Sign in again.");
      return;
    }
    ProblemResponses.write(
        response,
        mapper,
        HttpStatus.UNAUTHORIZED,
        "TOKEN_MISSING",
        "Sign in to use this endpoint.");
  }
}
