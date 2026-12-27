package com.travelassistant.platform;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProviderBuilder;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenTelemetry Java 1.16 setup (O1.1, NFR12). Every request gets a server span. Spans go to the
 * cluster collector over OTLP/HTTP when {@code OTEL_EXPORTER_OTLP_ENDPOINT} is set; when it is
 * empty the spans are still created and a warning is logged at startup.
 */
@Configuration
public class OpenTelemetryConfig {

  /** Instrumentation scope name used for the request spans. */
  static final String INSTRUMENTATION_NAME = "com.travelassistant";

  private static final Logger LOG = LoggerFactory.getLogger(OpenTelemetryConfig.class);

  /**
   * Builds the tracer provider. The exporter endpoint is the collector base URL; the traces path is
   * appended. The provider is flushed and closed when the application stops.
   *
   * @param exporterEndpoint base URL of the OTLP/HTTP collector, or empty
   * @return the tracer provider
   */
  @Bean(destroyMethod = "close")
  public SdkTracerProvider sdkTracerProvider(
      @Value("${app.otel.exporter-endpoint:}") String exporterEndpoint) {
    Resource resource =
        Resource.getDefault()
            .merge(
                Resource.create(
                    Attributes.of(AttributeKey.stringKey("service.name"), "travel-assistant")));
    SdkTracerProviderBuilder providers = SdkTracerProvider.builder().setResource(resource);
    if (exporterEndpoint == null || exporterEndpoint.isBlank()) {
      LOG.warn("OTEL_EXPORTER_OTLP_ENDPOINT is empty: traces are created but not exported.");
    } else {
      providers.addSpanProcessor(
          BatchSpanProcessor.builder(
                  OtlpHttpSpanExporter.builder().setEndpoint(tracesUrl(exporterEndpoint)).build())
              .build());
    }
    return providers.build();
  }

  /**
   * Returns the tracer used for request spans.
   *
   * @param provider the tracer provider
   * @return the tracer
   */
  @Bean
  public Tracer tracer(SdkTracerProvider provider) {
    return OpenTelemetrySdk.builder()
        .setTracerProvider(provider)
        .build()
        .getTracer(INSTRUMENTATION_NAME);
  }

  /**
   * Defines the {@code travel-agent.tool.called} counter (O1.4). The skeleton does not use it; U5
   * records tool calls through it.
   *
   * @param registry the meter registry
   * @return the counter
   */
  @Bean
  public Counter toolCalledCounter(MeterRegistry registry) {
    return Counter.builder("travel-agent.tool.called")
        .description("Calls to an online information tool (defined in U1, used from U5)")
        .register(registry);
  }

  /**
   * Builds the traces endpoint from the collector base URL.
   *
   * @param baseUrl the base URL
   * @return the OTLP/HTTP traces URL
   */
  static String tracesUrl(String baseUrl) {
    return baseUrl.endsWith("/") ? baseUrl + "v1/traces" : baseUrl + "/v1/traces";
  }
}
