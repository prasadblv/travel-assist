package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import org.junit.jupiter.api.Test;

/** OpenTelemetry 1.16 setup (O1.1): spans are created with or without a collector endpoint. */
class OpenTelemetryConfigTest {

  @Test
  void tracesUrlAppendsTheOtlpTracesPath() {
    assertThat(OpenTelemetryConfig.tracesUrl("http://otel-collector:4318"))
        .isEqualTo("http://otel-collector:4318/v1/traces");
    assertThat(OpenTelemetryConfig.tracesUrl("http://otel-collector:4318/"))
        .isEqualTo("http://otel-collector:4318/v1/traces");
  }

  @Test
  void createsValidSpansWhenNoCollectorEndpointIsConfigured() {
    SdkTracerProvider provider = new OpenTelemetryConfig().sdkTracerProvider("");
    try {
      Tracer tracer = new OpenTelemetryConfig().tracer(provider);
      Span span = tracer.spanBuilder("GET").startSpan();
      assertThat(span.getSpanContext().isValid()).isTrue();
      span.end();
    } finally {
      provider.close();
    }
  }

  @Test
  void buildsWithACollectorEndpointConfigured() {
    SdkTracerProvider provider =
        new OpenTelemetryConfig().sdkTracerProvider("http://localhost:4318");
    try {
      assertThat(new OpenTelemetryConfig().tracer(provider)).isNotNull();
    } finally {
      provider.close();
    }
  }
}
