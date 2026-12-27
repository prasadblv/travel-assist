package com.travelassistant.embedding;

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
 * Sends one JSON POST for a batch of texts and maps every failure to a stable {@link
 * EmbeddingErrorCode}. It logs the provider, the model, the count, the outcome, and the duration
 * only: never the API key or the text (change request 2, Part A).
 */
final class EmbeddingHttpTransport {

  private static final Logger LOG = LoggerFactory.getLogger(EmbeddingHttpTransport.class);
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
  private static final int TOO_MANY_REQUESTS = 429;
  private static final int SERVER_ERROR_FROM = 500;

  private final HttpClient http;

  /** Creates the transport with HTTP/1.1, which both supported providers accept. */
  EmbeddingHttpTransport() {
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
  EmbeddingHttpTransport(HttpClient http) {
    this.http = http;
  }

  /**
   * Posts a JSON body and returns the response body of a successful call.
   *
   * @param provider the provider being called
   * @param model the model name (for the log)
   * @param count the number of texts in the batch (for the log)
   * @param endpoint the full endpoint URI
   * @param headers request headers, including authentication
   * @param json the request body
   * @param timeout the time allowed for the call
   * @return the response body
   * @throws EmbeddingException with the stable code for the failure
   */
  String post(
      EmbeddingProvider provider,
      String model,
      int count,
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
    HttpResponse<String> response = send(provider, model, count, builder.build(), startedAt);
    int status = response.statusCode();
    if (status >= 200 && status < 300) {
      LOG.info(
          "embedding call completed: provider={} model={} count={} outcome=ok durationMs={}",
          provider.setting(),
          model,
          count,
          elapsedMillis(startedAt));
      return response.body();
    }
    EmbeddingErrorCode code = codeForStatus(status);
    LOG.warn(
        "embedding call failed: provider={} model={} count={} outcome={} status={} durationMs={}",
        provider.setting(),
        model,
        count,
        code,
        status,
        elapsedMillis(startedAt));
    throw new EmbeddingException(
        code,
        provider.setting() + " refused the embedding call (HTTP " + status + "). Try again later.");
  }

  private HttpResponse<String> send(
      EmbeddingProvider provider, String model, int count, HttpRequest request, long startedAt) {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (HttpTimeoutException timedOut) {
      LOG.warn(
          "embedding call timed out: provider={} model={} count={} outcome=timeout durationMs={}",
          provider.setting(),
          model,
          count,
          elapsedMillis(startedAt));
      throw new EmbeddingException(
          EmbeddingErrorCode.EMBEDDING_TIMEOUT,
          provider.setting() + " did not answer the embedding call in time.");
    } catch (IOException unreachable) {
      LOG.warn(
          "embedding call could not reach the provider: provider={} model={} count={} error={}"
              + " durationMs={}",
          provider.setting(),
          model,
          count,
          unreachable.getClass().getSimpleName(),
          elapsedMillis(startedAt));
      throw new EmbeddingException(
          EmbeddingErrorCode.EMBEDDING_UNAVAILABLE,
          provider.setting() + " could not be reached for embeddings.");
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new EmbeddingException(
          EmbeddingErrorCode.EMBEDDING_UNAVAILABLE,
          "The embedding call to " + provider.setting() + " was interrupted.");
    }
  }

  /**
   * Maps an HTTP status to a code. Rate limits and server errors are provider-side; other client
   * errors mean the request or the credentials were refused.
   */
  static EmbeddingErrorCode codeForStatus(int status) {
    if (status == TOO_MANY_REQUESTS || status >= SERVER_ERROR_FROM) {
      return EmbeddingErrorCode.EMBEDDING_UNAVAILABLE;
    }
    return EmbeddingErrorCode.EMBEDDING_REJECTED;
  }

  private static long elapsedMillis(long startedAt) {
    return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
  }
}
