package com.travelassistant.shared;

import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Builds RFC 9457 Problem Details that carry the stable contract error code. */
public final class Problems {

  private Problems() {}

  /**
   * Builds a Problem Details body.
   *
   * @param status HTTP status
   * @param code stable error code, placed in the {@code code} property
   * @param detail human-readable detail
   * @param field failing field name, or null
   * @return the problem
   */
  public static ProblemDetail of(HttpStatus status, String code, String detail, String field) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(URI.create("urn:travel-assistant:problem:" + code.toLowerCase(Locale.ROOT)));
    problem.setTitle(status.getReasonPhrase());
    problem.setProperty("code", code);
    if (field != null) {
      problem.setProperty("field", field);
    }
    return problem;
  }

  /**
   * Builds the Problem Details for a refusal.
   *
   * @param refusal the refusal
   * @return the problem
   */
  public static ProblemDetail of(ApiException refusal) {
    return of(refusal.getStatus(), refusal.getCode(), refusal.getMessage(), refusal.getField());
  }
}
