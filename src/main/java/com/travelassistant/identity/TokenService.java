package com.travelassistant.identity;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.travelassistant.shared.ApiException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;

/**
 * Issues, validates, and revokes the signed tokens (contract C5). The signing key is supplied from
 * the environment and must be at least 32 bytes (BR1.11). A token is valid when its signature
 * checks, it has not expired beyond the 60-second skew allowance, and it has not been revoked. A
 * revocation lookup that cannot complete fails closed with 503 (BR1.4, BR1.13).
 */
public class TokenService {

  /** Lifetime of a token from issue time (BR1.2). */
  public static final Duration TOKEN_LIFETIME = Duration.ofMinutes(60);

  /** Allowance for clock differences between replicas (BR1.11). */
  public static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

  private static final int MINIMUM_KEY_BYTES = 32;
  private static final String ROLE_CLAIM = "role";

  private final byte[] signingKey;
  private final TokenRevocationStore revocations;
  private final Clock clock;

  /**
   * Creates the service. The key is checked here so that a missing or short key stops startup.
   *
   * @param signingKey the signing key text from the environment; never logged
   * @param revocations the revocation store
   * @param clock source of time
   * @throws IllegalStateException when the key is missing or shorter than 32 bytes
   */
  public TokenService(String signingKey, TokenRevocationStore revocations, Clock clock) {
    byte[] keyBytes =
        signingKey == null ? new byte[0] : signingKey.getBytes(StandardCharsets.UTF_8);
    if (keyBytes.length < MINIMUM_KEY_BYTES) {
      throw new IllegalStateException(
          "APP_JWT_SECRET is required and must be at least 32 bytes; the application will not start.");
    }
    this.signingKey = keyBytes;
    this.revocations = revocations;
    this.clock = clock;
  }

  /**
   * Issues a token for a user who has just passed the credential check (BR1.2).
   *
   * @param userId the signed-in user
   * @param role the user's role
   * @return the token and its lifetime in seconds
   */
  public IssuedToken issue(UUID userId, Role role) {
    Instant issuedAt = clock.instant();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(userId.toString())
            .claim(ROLE_CLAIM, role.name())
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(issuedAt))
            .expirationTime(Date.from(issuedAt.plus(TOKEN_LIFETIME)))
            .build();
    SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
    try {
      jwt.sign(new MACSigner(signingKey));
    } catch (JOSEException signingFailure) {
      throw new IllegalStateException("Token signing failed.", signingFailure);
    }
    return new IssuedToken(jwt.serialize(), TOKEN_LIFETIME.toSeconds());
  }

  /**
   * Validates a token and builds the caller from its claims (BR1.4, BR1.6, BR1.11).
   *
   * @param token the serialized token from the Bearer header
   * @return the caller
   * @throws ApiException 401 TOKEN_INVALID for a bad signature, expiry, or revocation; 503
   *     DATABASE_UNAVAILABLE when the revocation lookup cannot complete
   */
  public Caller validate(String token) {
    SignedJWT jwt = parse(token);
    JWTClaimsSet claims = verifiedClaims(jwt);
    Instant now = clock.instant();
    Instant expiresAt = expiry(claims);
    if (now.isAfter(expiresAt.plus(CLOCK_SKEW))) {
      throw invalidToken();
    }
    String tokenId = jwtId(claims);
    if (isRevoked(tokenId)) {
      throw invalidToken();
    }
    return new Caller(subject(claims), role(claims), tokenId, expiresAt);
  }

  /**
   * Revokes the caller's token at sign-out (BR1.7).
   *
   * @param caller the caller whose token ends now
   * @throws ApiException 503 DATABASE_UNAVAILABLE when the revocation cannot be stored
   */
  public void revoke(Caller caller) {
    try {
      revocations.revoke(caller.tokenId(), clock.instant(), caller.tokenExpiresAt());
    } catch (DataAccessException unreachable) {
      throw databaseUnavailable();
    }
  }

  private SignedJWT parse(String token) {
    try {
      return SignedJWT.parse(token);
    } catch (ParseException malformed) {
      throw invalidToken();
    }
  }

  private JWTClaimsSet verifiedClaims(SignedJWT jwt) {
    JWSVerifier verifier = verifier();
    try {
      if (!jwt.verify(verifier)) {
        throw invalidToken();
      }
      return jwt.getJWTClaimsSet();
    } catch (JOSEException | ParseException rejected) {
      throw invalidToken();
    }
  }

  private JWSVerifier verifier() {
    try {
      return new MACVerifier(signingKey);
    } catch (JOSEException keyRejected) {
      throw new IllegalStateException("Token verification key is unusable.", keyRejected);
    }
  }

  private boolean isRevoked(String tokenId) {
    try {
      return revocations.isRevoked(tokenId);
    } catch (DataAccessException unreachable) {
      throw databaseUnavailable();
    }
  }

  private static Instant expiry(JWTClaimsSet claims) {
    Date expiration = claims.getExpirationTime();
    if (expiration == null) {
      throw invalidToken();
    }
    return expiration.toInstant();
  }

  private static String jwtId(JWTClaimsSet claims) {
    if (claims.getJWTID() == null) {
      throw invalidToken();
    }
    return claims.getJWTID();
  }

  private static UUID subject(JWTClaimsSet claims) {
    try {
      return UUID.fromString(claims.getSubject());
    } catch (IllegalArgumentException | NullPointerException malformed) {
      throw invalidToken();
    }
  }

  private static Role role(JWTClaimsSet claims) {
    try {
      return Role.valueOf(claims.getStringClaim(ROLE_CLAIM));
    } catch (ParseException | IllegalArgumentException | NullPointerException malformed) {
      throw invalidToken();
    }
  }

  private static ApiException invalidToken() {
    return new ApiException(
        HttpStatus.UNAUTHORIZED,
        "TOKEN_INVALID",
        "The token is invalid, expired, or revoked. Sign in again.");
  }

  private static ApiException databaseUnavailable() {
    return new ApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        "DATABASE_UNAVAILABLE",
        "The database is unavailable. Try again shortly.");
  }
}
