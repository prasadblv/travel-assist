package com.travelassistant.identity;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

/**
 * Security wiring for the walking skeleton: the token filter, the 401 responses, the public pages
 * and sign-in, and the Content Security Policy (security design, XSS note).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  /** BCrypt cost factor (S1.12). */
  static final int BCRYPT_COST = 12;

  private static final String CONTENT_SECURITY_POLICY =
      "default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; "
          + "img-src 'self' data:; object-src 'none'; base-uri 'none'; "
          + "form-action 'self'; frame-ancestors 'none'";

  /**
   * Returns the password encoder (BCrypt, cost 12; BR1.1, S1.12).
   *
   * @return the encoder
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(BCRYPT_COST);
  }

  /**
   * Creates the token service. A missing or short signing key stops startup (BR1.11).
   *
   * @param signingKey the signing key from the environment
   * @param revocations the revocation store
   * @param clock source of time
   * @return the token service
   */
  @Bean
  public TokenService tokenService(
      @Value("${app.jwt.signing-key:}") String signingKey,
      TokenRevocationStore revocations,
      Clock clock) {
    return new TokenService(signingKey, revocations, clock);
  }

  /**
   * Public paths on the application port (BR1.5): the sign-in and chat pages, the static assets
   * they load, and sign-in itself. Probes are not here: they are served only on the management port
   * (R1.5), so no probe path is reachable on the application port without a token.
   */
  static final String[] PUBLIC_PATHS = {
    "/", "/chat", "/index.html", "/app.js", "/app.css", "/favicon.ico", "/api/v1/login"
  };

  /** Probe paths. They are open only on the management port (R1.5, review R-03). */
  static final List<String> PROBE_PATHS =
      List.of("/actuator/health/liveness", "/actuator/health/readiness");

  /**
   * Serves the probes without a token, and only on the management port. Kubelet probes cannot send
   * a token; the management port is not routed by the ingress (NFR13). On the application port the
   * probe paths fall through to the token chain and are refused with 401 TOKEN_MISSING.
   *
   * @param http the builder
   * @param environment supplies the management port Spring Boot bound (local.management.port)
   * @return the chain
   * @throws Exception when the chain cannot be built
   */
  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public SecurityFilterChain managementProbeSecurityFilterChain(
      HttpSecurity http, Environment environment) throws Exception {
    RequestMatcher probeOnManagementPort =
        request ->
            PROBE_PATHS.contains(request.getRequestURI()) && onManagementPort(request, environment);
    http.securityMatcher(probeOnManagementPort)
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
    return http.build();
  }

  private static boolean onManagementPort(HttpServletRequest request, Environment environment) {
    Integer managementPort = environment.getProperty("local.management.port", Integer.class);
    return managementPort != null && request.getLocalPort() == managementPort;
  }

  /**
   * Builds the HTTP security chain. The public paths in {@link #PUBLIC_PATHS} are open; every other
   * endpoint needs a valid token (BR1.5, BR6.1).
   *
   * @param http the builder
   * @param tokenService validates tokens
   * @param mapper writes Problem Details
   * @return the chain
   * @throws Exception when the chain cannot be built
   */
  @Bean
  public SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http, TokenService tokenService, JsonMapper mapper) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            requests ->
                requests.requestMatchers(PUBLIC_PATHS).permitAll().anyRequest().authenticated())
        .addFilterBefore(
            new TokenAuthenticationFilter(tokenService, mapper),
            UsernamePasswordAuthenticationFilter.class)
        .exceptionHandling(
            handling ->
                handling.authenticationEntryPoint(new ProblemAuthenticationEntryPoint(mapper)))
        .headers(
            headers ->
                headers.contentSecurityPolicy(
                    policy -> policy.policyDirectives(CONTENT_SECURITY_POLICY)));
    return http.build();
  }
}
