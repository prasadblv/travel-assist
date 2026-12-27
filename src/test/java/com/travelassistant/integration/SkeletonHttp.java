package com.travelassistant.integration;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Small HTTP helper for the integration tests. It returns every status instead of throwing. */
final class SkeletonHttp {

  /** A response: status code, body text, and headers. */
  record Result(int status, String body, HttpHeaders headers) {}

  private final RestClient client;

  SkeletonHttp(int port) {
    this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  Result get(String path) {
    return client.get().uri(path).exchange((request, response) -> toResult(response));
  }

  /** A GET with an optional Bearer token (U2 account reads). */
  Result get(String path, String token) {
    return client
        .get()
        .uri(path)
        .headers(headers -> decorate(headers, token))
        .exchange((request, response) -> toResult(response));
  }

  /** A PUT with a JSON body and an optional Bearer token (U2 password change). */
  Result put(String path, String token, String json) {
    return client
        .put()
        .uri(path)
        .headers(headers -> decorate(headers, token))
        .body(json == null ? "" : json)
        .exchange((request, response) -> toResult(response));
  }

  Result post(String path, String token, String json) {
    return client
        .post()
        .uri(path)
        .headers(headers -> decorate(headers, token))
        .body(json == null ? "" : json)
        .exchange((request, response) -> toResult(response));
  }

  /**
   * Signs in and returns the token.
   *
   * @param username sign-in name
   * @param password plain password
   * @return the token from the 200 response
   */
  String signIn(String username, String password) {
    Result result =
        post(
            "/api/v1/login",
            null,
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    if (result.status() != 200) {
      throw new AssertionError(
          "sign-in expected 200 but was " + result.status() + ": " + result.body());
    }
    String marker = "\"token\":\"";
    int start = result.body().indexOf(marker) + marker.length();
    return result.body().substring(start, result.body().indexOf('"', start));
  }

  private static void decorate(HttpHeaders headers, String token) {
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) {
      headers.setBearerAuth(token);
    }
  }

  private static Result toResult(org.springframework.http.client.ClientHttpResponse response)
      throws java.io.IOException {
    return new Result(
        response.getStatusCode().value(),
        new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8),
        response.getHeaders());
  }
}
