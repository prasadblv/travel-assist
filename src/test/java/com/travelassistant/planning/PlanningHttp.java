package com.travelassistant.planning;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

/** HTTP helper for U3 integration tests. Returns every status instead of throwing on 4xx/5xx. */
final class PlanningHttp {

  /** A response with status, body text, and headers. */
  record Result(int status, String body, HttpHeaders headers) {}

  private static final Pattern TOKEN = Pattern.compile("\"token\":\"([^\"]+)\"");

  private final RestClient client;

  PlanningHttp(int port) {
    this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  Result get(String path, String token) {
    return client
        .get()
        .uri(path)
        .headers(headers -> decorate(headers, token))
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

  Result put(String path, String token, String json) {
    return client
        .put()
        .uri(path)
        .headers(headers -> decorate(headers, token))
        .body(json == null ? "" : json)
        .exchange((request, response) -> toResult(response));
  }

  Result delete(String path, String token) {
    return client
        .delete()
        .uri(path)
        .headers(headers -> decorate(headers, token))
        .exchange((request, response) -> toResult(response));
  }

  String signIn(String username, String password) {
    Result result =
        post(
            "/api/v1/login",
            null,
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    if (result.status() != 200) {
      throw new AssertionError("sign-in failed: " + result.status() + " " + result.body());
    }
    Matcher matcher = TOKEN.matcher(result.body());
    if (!matcher.find()) {
      throw new AssertionError("No token in login response");
    }
    return matcher.group(1);
  }

  private static void decorate(HttpHeaders headers, String token) {
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) {
      headers.setBearerAuth(token);
    }
  }

  private static Result toResult(ClientHttpResponse response) throws IOException {
    return new Result(
        response.getStatusCode().value(),
        new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8),
        response.getHeaders());
  }
}
