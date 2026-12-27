package com.travelassistant.identity;

import com.travelassistant.shared.ApiException;
import com.travelassistant.shared.ProblemResponses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the Bearer token on every request except login (FR1.4, BR1.5, BR1.6). A valid token sets
 * the caller. An invalid token is recorded and refused by the entry point with 401 TOKEN_INVALID. A
 * token whose revocation lookup cannot complete is refused with 503 (fail closed, BR1.4).
 */
public class TokenAuthenticationFilter extends OncePerRequestFilter {

  private static final String LOGIN_PATH = "/api/v1/login";
  private static final String BEARER_PREFIX = "Bearer ";

  private final TokenService tokenService;
  private final JsonMapper mapper;

  /**
   * Creates the filter.
   *
   * @param tokenService validates tokens
   * @param mapper writes refusals as Problem Details
   */
  public TokenAuthenticationFilter(TokenService tokenService, JsonMapper mapper) {
    this.tokenService = tokenService;
    this.mapper = mapper;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return LOGIN_PATH.equals(request.getServletPath());
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String token = bearerToken(request);
    if (token != null && !authenticate(token, request, response)) {
      return;
    }
    chain.doFilter(request, response);
  }

  /**
   * Validates the token and sets the security context.
   *
   * @return false when the response has already been written (database unavailable)
   */
  private boolean authenticate(
      String token, HttpServletRequest request, HttpServletResponse response) throws IOException {
    try {
      Caller caller = tokenService.validate(token);
      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(new CallerAuthentication(caller));
      SecurityContextHolder.setContext(context);
      return true;
    } catch (ApiException refusal) {
      if (refusal.getStatus() == HttpStatus.SERVICE_UNAVAILABLE) {
        ProblemResponses.write(
            response, mapper, refusal.getStatus(), refusal.getCode(), refusal.getMessage());
        return false;
      }
      request.setAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE, refusal.getCode());
      return true;
    }
  }

  private static String bearerToken(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (header == null || !header.startsWith(BEARER_PREFIX)) {
      return null;
    }
    String token = header.substring(BEARER_PREFIX.length()).trim();
    return token.isEmpty() ? null : token;
  }
}
