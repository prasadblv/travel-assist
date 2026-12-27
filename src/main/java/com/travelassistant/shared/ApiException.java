package com.travelassistant.shared;

import org.springframework.http.HttpStatus;

/**
 * A refusal with a stable error code (contract error model). The global handler and the security
 * entry point turn it into an RFC 9457 Problem Details response.
 */
public class ApiException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient HttpStatus status;
  private final String code;
  private final String field;

  /**
   * Creates a refusal that does not name a field.
   *
   * @param status HTTP status of the refusal
   * @param code stable error code, for example TOKEN_INVALID
   * @param detail human-readable detail; must not echo secrets or message text
   */
  public ApiException(HttpStatus status, String code, String detail) {
    this(status, code, detail, null);
  }

  /**
   * Creates a refusal.
   *
   * @param status HTTP status of the refusal
   * @param code stable error code
   * @param detail human-readable detail
   * @param field name of the field that failed, or null
   */
  public ApiException(HttpStatus status, String code, String detail, String field) {
    super(detail);
    this.status = status;
    this.code = code;
    this.field = field;
  }

  /**
   * Returns the HTTP status.
   *
   * @return status of the refusal
   */
  public HttpStatus getStatus() {
    return status;
  }

  /**
   * Returns the stable error code.
   *
   * @return error code
   */
  public String getCode() {
    return code;
  }

  /**
   * Returns the failing field name.
   *
   * @return field name, or null when none applies
   */
  public String getField() {
    return field;
  }
}
