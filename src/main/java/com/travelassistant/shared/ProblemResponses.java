package com.travelassistant.shared;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes Problem Details straight to a servlet response. Used where a refusal happens outside the
 * MVC dispatch, such as the token filter and the 401 entry point.
 */
public final class ProblemResponses {

  /** Media type of RFC 9457 problem responses. */
  public static final String PROBLEM_JSON = "application/problem+json";

  private ProblemResponses() {}

  /**
   * Writes a Problem Details response with the stable code.
   *
   * @param response target response
   * @param mapper JSON mapper
   * @param status HTTP status
   * @param code stable error code
   * @param detail human-readable detail
   * @throws IOException when the response cannot be written
   */
  public static void write(
      HttpServletResponse response,
      JsonMapper mapper,
      HttpStatus status,
      String code,
      String detail)
      throws IOException {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("type", "urn:travel-assistant:problem:" + code.toLowerCase(java.util.Locale.ROOT));
    body.put("title", status.getReasonPhrase());
    body.put("status", status.value());
    body.put("detail", detail);
    body.put("code", code);
    response.setStatus(status.value());
    response.setContentType(PROBLEM_JSON);
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write(mapper.writeValueAsString(body));
    response.getWriter().flush();
  }
}
