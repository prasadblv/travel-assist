package com.travelassistant.externalinfo;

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
 * Sends one GET or POST to an online source and maps every failure to a stable {@link
 * ExternalInfoErrorCode}. It logs the source, the operation, the outcome, and the duration only:
 * never the request URL (OpenWeatherMap carries its key in the query), the headers, or the body.
 */
final class ExternalHttpTransport {

  private static final Logger LOG = LoggerFactory.getLogger(ExternalHttpTransport.class);
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final int OK_FROM = 200;
  private static final int OK_TO = 299;
  private static final int TOO_MANY_REQUESTS = 429;
  private static final int SERVER_ERROR_FROM = 500;

  private final HttpClient http;

  /** Creates the transport with HTTP/1.1, which the online sources accept. */
  ExternalHttpTransport() {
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
  ExternalHttpTransport(HttpClient http) {
    this.http = http;
  }

  /**
   * Sends a GET and returns the body of a successful answer.
   *
   * @param source the source's name, for the message and the log
   * @param operation the operation, for the log (for example {@code forecast})
   * @param uri the full request URI
   * @param headers request headers, including any authentication
   * @param timeout the time allowed for the call
   * @return the response body
   * @throws ExternalInfoException with the stable code for the failure
   */
  String get(
      String source, String operation, URI uri, Map<String, String> headers, Duration timeout) {
    HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(timeout).GET();
    return send(source, operation, builder, headers);
  }

  /**
   * Sends a JSON POST and returns the body of a successful answer.
   *
   * @param source the source's name, for the message and the log
   * @param operation the operation, for the log
   * @param uri the full request URI
   * @param headers request headers, including any authentication
   * @param json the request body
   * @param timeout the time allowed for the call
   * @return the response body
   * @throws ExternalInfoException with the stable code for the failure
   */
  String post(
      String source,
      String operation,
      URI uri,
      Map<String, String> headers,
      String json,
      Duration timeout) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(uri)
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
    return send(source, operation, builder, headers);
  }

  private String send(
      String source, String operation, HttpRequest.Builder builder, Map<String, String> headers) {
    headers.forEach(builder::header);
    long startedAt = System.nanoTime();
    HttpResponse<String> response;
    try {
      response =
          http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (HttpTimeoutException timedOut) {
      LOG.warn(
          "external call timed out: source={} operation={} outcome=timeout durationMs={}",
          source,
          operation,
          elapsedMillis(startedAt));
      throw new ExternalInfoException(
          ExternalInfoErrorCode.EXTERNAL_TIMEOUT, source + " did not answer in time.");
    } catch (IOException unreachable) {
      LOG.warn(
          "external call could not reach the source: source={} operation={} error={}"
              + " durationMs={}",
          source,
          operation,
          unreachable.getClass().getSimpleName(),
          elapsedMillis(startedAt));
      throw new ExternalInfoException(
          ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE, source + " could not be reached.");
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new ExternalInfoException(
          ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE, source + " call was interrupted.");
    }
    int status = response.statusCode();
    if (status >= OK_FROM && status <= OK_TO) {
      LOG.info(
          "external call completed: source={} operation={} outcome=ok durationMs={}",
          source,
          operation,
          elapsedMillis(startedAt));
      return response.body();
    }
    ExternalInfoErrorCode code = codeForStatus(status);
    LOG.warn(
        "external call failed: source={} operation={} outcome={} status={} durationMs={}",
        source,
        operation,
        code,
        status,
        elapsedMillis(startedAt));
    throw new ExternalInfoException(code, source + " answered with HTTP " + status + ".");
  }

  /**
   * Maps an HTTP status to a code. Rate limits and server errors are on the source side; other
   * client errors mean the request or the credentials were refused.
   *
   * @param status the HTTP status
   * @return the stable code
   */
  static ExternalInfoErrorCode codeForStatus(int status) {
    if (status == TOO_MANY_REQUESTS || status >= SERVER_ERROR_FROM) {
      return ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE;
    }
    return ExternalInfoErrorCode.EXTERNAL_REJECTED;
  }

  private static long elapsedMillis(long startedAt) {
    return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
  }
}
