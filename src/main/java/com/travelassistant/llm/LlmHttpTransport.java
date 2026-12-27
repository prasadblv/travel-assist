package com.travelassistant.llm;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends one JSON POST to a provider and maps every failure to a stable {@link LlmErrorCode}. Shared
 * by the three adapters. It logs the provider, the model, the outcome, and the duration only: never
 * the API key, the prompt, or the reply text (BR1.16).
 */
final class LlmHttpTransport {

  private static final Logger LOG = LoggerFactory.getLogger(LlmHttpTransport.class);
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
  private static final int TOO_MANY_REQUESTS = 429;
  private static final int SERVER_ERROR_FROM = 500;

  private final HttpClient http;

  /** Creates the transport with HTTP/1.1, which every supported provider accepts. */
  LlmHttpTransport() {
    this(
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(CONNECT_TIMEOUT)
            .build());
  }

  /**
   * Creates the transport over a supplied client (used by tests).
   *
   * @param http the HTTP client
   */
  LlmHttpTransport(HttpClient http) {
    this.http = http;
  }

  /**
   * Posts a JSON body and returns the response body of a successful call.
   *
   * @param provider the provider being called (for the log and the error message)
   * @param model the model name (for the log)
   * @param endpoint the full endpoint URI
   * @param headers request headers, including authentication
   * @param json the request body
   * @param timeout the time allowed for the call
   * @return the response body
   * @throws LlmException with the stable code for the failure
   */
  String post(
      LlmProvider provider,
      String model,
      URI endpoint,
      Map<String, String> headers,
      String json,
      Duration timeout) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(endpoint)
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
    headers.forEach(builder::header);

    long startedAt = System.nanoTime();
    HttpResponse<String> response = send(provider, model, builder.build(), startedAt);
    long durationMs = elapsedMillis(startedAt);
    int status = response.statusCode();
    if (status >= 200 && status < 300) {
      LOG.info(
          "llm call completed: provider={} model={} status={} durationMs={}",
          provider.setting(),
          model,
          status,
          durationMs);
      return response.body();
    }
    LlmErrorCode code = codeForStatus(status);
    LOG.warn(
        "llm call failed: provider={} model={} status={} code={} durationMs={}",
        provider.setting(),
        model,
        status,
        code,
        durationMs);
    throw new LlmException(
        code, provider.setting() + " refused the call (HTTP " + status + "). Try again later.");
  }

  private HttpResponse<String> send(
      LlmProvider provider, String model, HttpRequest request, long startedAt) {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (HttpTimeoutException timedOut) {
      LOG.warn(
          "llm call timed out: provider={} model={} durationMs={}",
          provider.setting(),
          model,
          elapsedMillis(startedAt));
      throw new LlmException(
          LlmErrorCode.LLM_TIMEOUT, provider.setting() + " did not answer in time.");
    } catch (IOException unreachable) {
      LOG.warn(
          "llm call could not reach the provider: provider={} model={} error={} durationMs={}",
          provider.setting(),
          model,
          unreachable.getClass().getSimpleName(),
          elapsedMillis(startedAt));
      throw new LlmException(
          LlmErrorCode.LLM_UNAVAILABLE, provider.setting() + " could not be reached.");
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new LlmException(
          LlmErrorCode.LLM_UNAVAILABLE, "The call to " + provider.setting() + " was interrupted.");
    }
  }

  /**
   * Maps an HTTP status to a code. Rate limits and server errors are provider-side and may pass
   * with a retry; other client errors mean the request or the credentials were refused.
   */
  static LlmErrorCode codeForStatus(int status) {
    if (status == TOO_MANY_REQUESTS || status >= SERVER_ERROR_FROM) {
      return LlmErrorCode.LLM_UNAVAILABLE;
    }
    return LlmErrorCode.LLM_REJECTED;
  }

  private static long elapsedMillis(long startedAt) {
    return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
  }
}
