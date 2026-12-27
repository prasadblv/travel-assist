package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

/** Token filter (FR1.4, BR1.5, BR1.6) and the 401 entry point. */
class TokenAuthenticationFilterTest {

  private static final String KEY = "unit-test-signing-key-with-at-least-32-bytes";
  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID USER_ID = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

  private TokenRevocationStore revocations;
  private TokenService tokens;
  private TokenAuthenticationFilter filter;
  private JsonMapper mapper;

  @BeforeEach
  void setUp() {
    revocations = mock(TokenRevocationStore.class);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    tokens = new TokenService(KEY, revocations, clock);
    mapper = JsonMapper.builder().build();
    filter = new TokenAuthenticationFilter(tokens, mapper);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void requestWithoutTokenPassesThroughAnonymously() throws Exception {
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(chain.getRequest()).isNotNull();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(request.getAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE)).isNull();
  }

  @Test
  void validTokenSetsCallerForTheRequest() throws Exception {
    String token = tokens.issue(USER_ID, Role.TRAVELLER).token();
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    request.addHeader("Authorization", "Bearer " + token);
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(chain.getRequest()).isNotNull();
    Caller caller = CurrentCaller.require();
    assertThat(caller.userId()).isEqualTo(USER_ID);
    assertThat(caller.role()).isEqualTo(Role.TRAVELLER);
  }

  @Test
  void invalidTokenIsRecordedForTheEntryPointAndNotServed() throws Exception {
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    request.addHeader("Authorization", "Bearer not-a-real-token");
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(request.getAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE))
        .isEqualTo("TOKEN_INVALID");
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void loginPathIsNotFiltered() {
    assertThat(filter.shouldNotFilter(request("/api/v1/login"))).isTrue();
    assertThat(filter.shouldNotFilter(request("/api/v1/chat/messages"))).isFalse();
  }

  @Test
  void databaseOutageDuringRevocationCheckGivesServiceUnavailableAndStopsTheRequest()
      throws Exception {
    String token = tokens.issue(USER_ID, Role.TRAVELLER).token();
    when(revocations.isRevoked(anyString()))
        .thenThrow(new DataAccessResourceFailureException("database is down"));
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    request.addHeader("Authorization", "Bearer " + token);
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("DATABASE_UNAVAILABLE");
    assertThat(chain.getRequest()).isNull();
  }

  @Test
  void entryPointAnswersMissingTokenWithTokenMissing() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ProblemAuthenticationEntryPoint(mapper)
        .commence(
            request("/api/v1/chat/messages"),
            response,
            new org.springframework.security.authentication.InsufficientAuthenticationException(
                "anonymous"));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("\"code\":\"TOKEN_MISSING\"");
    assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
  }

  @Test
  void entryPointAnswersRefusedTokenWithTokenInvalid() throws Exception {
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    request.setAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE, "TOKEN_INVALID");
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ProblemAuthenticationEntryPoint(mapper)
        .commence(
            request,
            response,
            new org.springframework.security.authentication.InsufficientAuthenticationException(
                "refused"));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("\"code\":\"TOKEN_INVALID\"");
    assertThat(response.getContentType()).startsWith("application/problem+json");
  }

  @Test
  void expiredTokenIsRefusedNotServed() throws Exception {
    // Past the 60-minute lifetime plus the 60-second skew allowance (BR1.4, BR1.11).
    Clock clockAfterExpiry =
        Clock.fixed(NOW.plus(Duration.ofMinutes(60)).plusSeconds(61), ZoneOffset.UTC);
    TokenService later = new TokenService(KEY, revocations, clockAfterExpiry);
    String token = tokens.issue(USER_ID, Role.TRAVELLER).token();
    MockHttpServletRequest request = request("/api/v1/chat/messages");
    request.addHeader("Authorization", "Bearer " + token);
    MockFilterChain chain = new MockFilterChain();
    TokenAuthenticationFilter laterFilter = new TokenAuthenticationFilter(later, mapper);

    laterFilter.doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(request.getAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE))
        .isEqualTo("TOKEN_INVALID");
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  private static MockHttpServletRequest request(String path) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
    request.setServletPath(path);
    return request;
  }
}
