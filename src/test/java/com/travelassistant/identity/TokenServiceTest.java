package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.travelassistant.shared.ApiException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;

/** Token service (BR1.2, BR1.4, BR1.7, BR1.11, BR1.13). Uses a fixed clock and a store mock. */
class TokenServiceTest {

  private static final String SIGNING_KEY = "unit-test-signing-key-with-at-least-32-bytes";
  private static final String OTHER_KEY = "a-different-signing-key-also-32-bytes-long";
  private static final Instant ISSUED_AT = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

  private TokenRevocationStore revocations;

  @BeforeEach
  void setUp() {
    revocations = mock(TokenRevocationStore.class);
  }

  @Test
  void issuedTokenExpiresSixtyMinutesAfterIssue() throws Exception {
    IssuedToken issued = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER);

    Date expiry = SignedJWT.parse(issued.token()).getJWTClaimsSet().getExpirationTime();
    assertThat(expiry.toInstant()).isEqualTo(ISSUED_AT.plus(Duration.ofMinutes(60)));
    assertThat(issued.expiresInSeconds()).isEqualTo(3600L);
  }

  @Test
  void servesValidTokenAndBuildsCallerFromClaims() {
    String token = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.ADMINISTRATOR).token();

    Caller caller = service(SIGNING_KEY, ISSUED_AT.plus(Duration.ofMinutes(5))).validate(token);

    assertThat(caller.userId()).isEqualTo(USER_ID);
    assertThat(caller.role()).isEqualTo(Role.ADMINISTRATOR);
    assertThat(caller.tokenId()).isNotBlank();
    assertThat(caller.tokenExpiresAt()).isEqualTo(ISSUED_AT.plus(Duration.ofMinutes(60)));
  }

  @Test
  void refusesTokenExpiredBeyondSixtySecondSkew() {
    String token = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER).token();
    TokenService later =
        service(SIGNING_KEY, ISSUED_AT.plus(Duration.ofMinutes(60)).plusSeconds(61));

    assertRefusedWithCode(() -> later.validate(token), "TOKEN_INVALID", HttpStatus.UNAUTHORIZED);
  }

  @Test
  void acceptsTokenExpiredWithinSixtySecondSkew() {
    String token = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER).token();
    TokenService withinSkew =
        service(SIGNING_KEY, ISSUED_AT.plus(Duration.ofMinutes(60)).plusSeconds(30));

    assertThat(withinSkew.validate(token).userId()).isEqualTo(USER_ID);
  }

  @Test
  void refusesRevokedToken() {
    String token = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER).token();
    when(revocations.isRevoked(anyString())).thenReturn(true);

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(token),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refusesTokenSignedWithAnotherKey() {
    String foreign = service(OTHER_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER).token();

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(foreign),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refusesMalformedToken() {
    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate("not-a-token"),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void failsClosedWithServiceUnavailableWhenRevocationLookupFails() {
    String token = service(SIGNING_KEY, ISSUED_AT).issue(USER_ID, Role.TRAVELLER).token();
    when(revocations.isRevoked(anyString()))
        .thenThrow(new DataAccessResourceFailureException("database is down"));

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(token),
        "DATABASE_UNAVAILABLE",
        HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void refusesToStartWithoutSigningKey() {
    assertThatThrownBy(() -> new TokenService(null, revocations, fixedClock(ISSUED_AT)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("APP_JWT_SECRET");
  }

  @Test
  void refusesToStartWithKeyShorterThanThirtyTwoBytes() {
    assertThatThrownBy(() -> new TokenService("x".repeat(31), revocations, fixedClock(ISSUED_AT)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void revokeStoresTokenIdAndExpiry() {
    TokenService tokens = service(SIGNING_KEY, ISSUED_AT.plus(Duration.ofMinutes(10)));
    Caller caller =
        new Caller(USER_ID, Role.TRAVELLER, "token-id-1", ISSUED_AT.plus(Duration.ofMinutes(60)));

    tokens.revoke(caller);

    verify(revocations)
        .revoke(
            "token-id-1",
            ISSUED_AT.plus(Duration.ofMinutes(10)),
            ISSUED_AT.plus(Duration.ofMinutes(60)));
  }

  @Test
  void revokeFailsWithServiceUnavailableWhenDatabaseIsDown() {
    Caller caller = new Caller(USER_ID, Role.TRAVELLER, "token-id-2", ISSUED_AT);
    org.mockito.Mockito.doThrow(new DataAccessResourceFailureException("down"))
        .when(revocations)
        .revoke(any(), any(), any());

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).revoke(caller),
        "DATABASE_UNAVAILABLE",
        HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void refusesSignedTokenWithoutExpiry() throws Exception {
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(USER_ID.toString())
            .claim("role", "TRAVELLER")
            .jwtID("token-no-expiry")
            .build();

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(signed(claims)),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refusesSignedTokenWithoutTokenId() throws Exception {
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(USER_ID.toString())
            .claim("role", "TRAVELLER")
            .expirationTime(Date.from(ISSUED_AT.plus(Duration.ofMinutes(60))))
            .build();

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(signed(claims)),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refusesSignedTokenWhoseSubjectIsNotAUserId() throws Exception {
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject("not-a-user-id")
            .claim("role", "TRAVELLER")
            .jwtID("token-bad-subject")
            .expirationTime(Date.from(ISSUED_AT.plus(Duration.ofMinutes(60))))
            .build();

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(signed(claims)),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refusesSignedTokenWithAnUnknownRole() throws Exception {
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(USER_ID.toString())
            .claim("role", "GUEST")
            .jwtID("token-bad-role")
            .expirationTime(Date.from(ISSUED_AT.plus(Duration.ofMinutes(60))))
            .build();

    assertRefusedWithCode(
        () -> service(SIGNING_KEY, ISSUED_AT).validate(signed(claims)),
        "TOKEN_INVALID",
        HttpStatus.UNAUTHORIZED);
  }

  private static String signed(JWTClaimsSet claims) {
    SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
    try {
      jwt.sign(new MACSigner(SIGNING_KEY.getBytes(StandardCharsets.UTF_8)));
    } catch (com.nimbusds.jose.JOSEException signingFailure) {
      throw new IllegalStateException("Test token could not be signed.", signingFailure);
    }
    return jwt.serialize();
  }

  private TokenService service(String key, Instant now) {
    return new TokenService(key, revocations, fixedClock(now));
  }

  private static Clock fixedClock(Instant now) {
    return Clock.fixed(now, ZoneOffset.UTC);
  }

  private static void assertRefusedWithCode(
      Runnable action, String expectedCode, HttpStatus expectedStatus) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo(expectedCode);
              assertThat(refusal.getStatus()).isEqualTo(expectedStatus);
            });
  }
}
