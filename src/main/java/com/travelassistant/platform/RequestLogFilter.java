package com.travelassistant.platform;

import com.travelassistant.identity.AuthRequestAttributes;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/**
 * Traces every request, records its duration per route (O1.3), and writes one JSON log line per
 * request (O1.2). The line carries the trace id, route, status and duration, and the stable reason
 * codes of a refusal. It never carries a token, a password, a query string, or message text.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogFilter extends OncePerRequestFilter {

  /** Route label used when no handler matched the request. */
  static final String UNMATCHED_ROUTE = "unmatched";

  private static final Logger LOG = LoggerFactory.getLogger("com.travelassistant.request");
  private static final String DURATION_METRIC = "travel-agent.request.duration";

  private final Tracer tracer;
  private final MeterRegistry meters;
  private final JsonMapper mapper;
  private final Consumer<String> sink;

  /**
   * Creates the filter that writes to the application log.
   *
   * @param tracer OpenTelemetry tracer
   * @param meters meter registry for the duration timer
   * @param mapper JSON mapper for the log line
   */
  @Autowired
  public RequestLogFilter(Tracer tracer, MeterRegistry meters, JsonMapper mapper) {
    this(tracer, meters, mapper, LOG::info);
  }

  /**
   * Creates the filter with an explicit line sink (used by tests).
   *
   * @param tracer OpenTelemetry tracer
   * @param meters meter registry for the duration timer
   * @param mapper JSON mapper for the log line
   * @param sink receives each JSON log line
   */
  RequestLogFilter(Tracer tracer, MeterRegistry meters, JsonMapper mapper, Consumer<String> sink) {
    this.tracer = tracer;
    this.meters = meters;
    this.mapper = mapper;
    this.sink = sink;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    long startNanos = System.nanoTime();
    Span span = tracer.spanBuilder(request.getMethod()).setSpanKind(SpanKind.SERVER).startSpan();
    try (Scope ignored = span.makeCurrent()) {
      chain.doFilter(request, response);
    } catch (IOException | ServletException | RuntimeException failure) {
      span.recordException(failure);
      span.setStatus(StatusCode.ERROR);
      throw failure;
    } finally {
      finish(request, response, span, System.nanoTime() - startNanos);
    }
  }

  private void finish(
      HttpServletRequest request, HttpServletResponse response, Span span, long durationNanos) {
    String route = routeOf(request);
    int status = response.getStatus();
    span.updateName(request.getMethod() + " " + route);
    span.setAttribute("http.request.method", request.getMethod());
    span.setAttribute("http.route", route);
    span.setAttribute("http.response.status_code", status);
    span.end();
    Timer.builder(DURATION_METRIC)
        .tag("route", route)
        .register(meters)
        .record(Duration.ofNanos(durationNanos));
    sink.accept(logLine(request, route, status, span.getSpanContext().getTraceId(), durationNanos));
  }

  private String logLine(
      HttpServletRequest request, String route, int status, String traceId, long durationNanos) {
    Map<String, Object> line = new LinkedHashMap<>();
    line.put("event", "http.request");
    line.put("traceId", traceId);
    line.put("method", request.getMethod());
    line.put("route", route);
    line.put("status", status);
    line.put("durationMs", Duration.ofNanos(durationNanos).toMillis());
    putIfPresent(
        line, "tokenRefusalCode", request.getAttribute(AuthRequestAttributes.TOKEN_REFUSAL_CODE));
    putIfPresent(
        line,
        "signInFailureReason",
        request.getAttribute(AuthRequestAttributes.SIGN_IN_FAILURE_REASON));
    return mapper.writeValueAsString(line);
  }

  private static void putIfPresent(Map<String, Object> line, String key, Object value) {
    if (value != null) {
      line.put(key, value);
    }
  }

  /**
   * Returns the route template of the request, such as {@code /api/v1/login}, or {@value
   * #UNMATCHED_ROUTE} when no handler matched. The raw path is never used, so the metric has a
   * bounded set of labels.
   *
   * @param request the request
   * @return the route label
   */
  static String routeOf(HttpServletRequest request) {
    Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
    return pattern instanceof String route ? route : UNMATCHED_ROUTE;
  }
}
