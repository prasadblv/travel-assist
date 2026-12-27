package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.identity.AuthRequestAttributes;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/** Request log and trace per request (O1.1 to O1.3, O1.5). */
class RequestLogFilterTest {

  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private final List<String> lines = new ArrayList<>();
  private final Tracer tracer =
      OpenTelemetrySdk.builder()
          .setTracerProvider(SdkTracerProvider.builder().build())
          .build()
          .getTracer("test");

  private RequestLogFilter filter() {
    return new RequestLogFilter(tracer, meters, JsonMapper.builder().build(), lines::add);
  }

  @Test
  void writesOneJsonLineWithRouteStatusAndTraceIdAndNoQueryString() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/login");
    request.setQueryString("token=super-secret");
    request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/v1/login");

    filter().doFilter(request, new MockHttpServletResponse(), statusChain(401));

    assertThat(lines).hasSize(1);
    String line = lines.get(0);
    assertThat(line).contains("\"event\":\"http.request\"");
    assertThat(line).contains("\"route\":\"/api/v1/login\"");
    assertThat(line).contains("\"status\":401");
    assertThat(line).contains("\"method\":\"POST\"");
    assertThat(line).containsPattern("\"traceId\":\"[0-9a-f]{32}\"");
    assertThat(line).doesNotContain("super-secret").doesNotContain("token=");
  }

  @Test
  void labelsAnUnmatchedRequestWithTheUnmatchedRoute() throws Exception {
    filter()
        .doFilter(
            new MockHttpServletRequest("GET", "/no/such/path"),
            new MockHttpServletResponse(),
            statusChain(404));

    assertThat(lines.get(0)).contains("\"route\":\"unmatched\"");
    assertThat(meters.find("travel-agent.request.duration").tag("route", "unmatched").timer())
        .isNotNull();
  }

  @Test
  void includesTheSignInFailureReasonWhenOneWasRecorded() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/login");
    FilterChain chain =
        (req, res) -> {
          req.setAttribute(AuthRequestAttributes.SIGN_IN_FAILURE_REASON, "CREDENTIALS_INVALID");
          ((HttpServletResponse) res).setStatus(401);
        };

    filter().doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(lines.get(0)).contains("\"signInFailureReason\":\"CREDENTIALS_INVALID\"");
  }

  @Test
  void recordsTheDurationTimerPerRoute() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/chat/messages");
    request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/v1/chat/messages");

    filter().doFilter(request, new MockHttpServletResponse(), statusChain(200));

    assertThat(
            meters
                .find("travel-agent.request.duration")
                .tag("route", "/api/v1/chat/messages")
                .timer()
                .count())
        .isEqualTo(1L);
  }

  @Test
  void rethrowsAFailureAndStillWritesTheLogLine() {
    FilterChain failing =
        (req, res) -> {
          throw new IllegalStateException("boom");
        };

    assertThatThrownBy(
            () ->
                filter()
                    .doFilter(
                        new MockHttpServletRequest("GET", "/api/v1/chat/messages"),
                        new MockHttpServletResponse(),
                        failing))
        .isInstanceOf(IllegalStateException.class);
    assertThat(lines).hasSize(1);
  }

  private static FilterChain statusChain(int status) {
    return (req, res) -> ((HttpServletResponse) res).setStatus(status);
  }

  @Test
  void passesTheRequestDownTheChain() throws Exception {
    MockFilterChain chain = new MockFilterChain();

    filter().doFilter(new MockHttpServletRequest("GET", "/"), new MockHttpServletResponse(), chain);

    assertThat(chain.getRequest()).isNotNull();
  }
}
