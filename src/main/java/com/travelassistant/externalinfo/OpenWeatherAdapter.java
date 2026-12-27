package com.travelassistant.externalinfo;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The OpenWeatherMap adapter (FR5.1, US5.1). It names the destination through the Geocoding API
 * ({@code GET /geo/1.0/direct}), then reads the 5-day forecast in three-hour steps ({@code GET
 * /data/2.5/forecast}) in metric units. The key travels in the query string, so the transport never
 * logs the URL. Days are summarised: the lowest minimum, the highest maximum, and the first
 * description of the day, in UTC.
 */
final class OpenWeatherAdapter implements WeatherSource {

  /** The name shown to travellers and in the log. */
  static final String LABEL = "OpenWeatherMap";

  private final String baseUrl;
  private final String apiKey;
  private final Duration timeout;
  private final JsonMapper mapper;
  private final ExternalHttpTransport transport;

  /**
   * Creates the adapter from validated settings.
   *
   * @param baseUrl the absolute base URL
   * @param apiKey the API key
   * @param timeout the time allowed for each call
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  OpenWeatherAdapter(
      String baseUrl,
      String apiKey,
      Duration timeout,
      JsonMapper mapper,
      ExternalHttpTransport transport) {
    this.baseUrl = stripTrailingSlashes(baseUrl);
    this.apiKey = apiKey;
    this.timeout = timeout;
    this.mapper = mapper;
    this.transport = transport;
  }

  @Override
  public List<WeatherDay> forecast(String destination, LocalDate startDate, LocalDate endDate) {
    Coordinates place = locate(destination);
    String url =
        baseUrl
            + "/data/2.5/forecast?lat="
            + coordinate(place.latitude())
            + "&lon="
            + coordinate(place.longitude())
            + "&units=metric&appid="
            + encode(apiKey);
    String body = transport.get(LABEL, "forecast", URI.create(url), Map.of(), timeout);
    return toDays(ExternalReplies.parse(mapper, body, LABEL), startDate, endDate);
  }

  private Coordinates locate(String destination) {
    String url =
        baseUrl + "/geo/1.0/direct?q=" + encode(destination) + "&limit=1&appid=" + encode(apiKey);
    String body = transport.get(LABEL, "geocode", URI.create(url), Map.of(), timeout);
    JsonNode matches = ExternalReplies.parse(mapper, body, LABEL);
    if (!matches.isArray()) {
      throw ExternalReplies.malformed(LABEL);
    }
    if (matches.isEmpty()) {
      throw new ExternalInfoException(
          ExternalInfoErrorCode.NOT_LOCATED, LABEL + " could not find the destination.");
    }
    JsonNode first = matches.get(0);
    if (!first.path("lat").isNumber() || !first.path("lon").isNumber()) {
      throw ExternalReplies.malformed(LABEL);
    }
    return new Coordinates(first.path("lat").asDouble(), first.path("lon").asDouble());
  }

  /**
   * Summarises the forecast steps that fall inside the trip window, one entry per day.
   *
   * @param root the forecast reply
   * @param startDate the first travel day
   * @param endDate the last travel day
   * @return the day summaries in date order; empty when no covered day is in the window
   */
  private static List<WeatherDay> toDays(JsonNode root, LocalDate startDate, LocalDate endDate) {
    JsonNode steps = root.path("list");
    if (!steps.isArray()) {
      throw ExternalReplies.malformed(LABEL);
    }
    Map<LocalDate, DayAccumulator> days = new LinkedHashMap<>();
    for (JsonNode step : steps) {
      LocalDate date = dateOf(step.path("dt_txt").asString());
      if (date.isBefore(startDate) || date.isAfter(endDate)) {
        continue;
      }
      JsonNode main = step.path("main");
      if (!main.path("temp_min").isNumber() || !main.path("temp_max").isNumber()) {
        throw ExternalReplies.malformed(LABEL);
      }
      String description = step.path("weather").path(0).path("description").asString("");
      days.computeIfAbsent(date, day -> new DayAccumulator(description))
          .add(main.path("temp_min").asDouble(), main.path("temp_max").asDouble());
    }
    List<WeatherDay> summary = new ArrayList<>(days.size());
    days.forEach(
        (date, day) ->
            summary.add(new WeatherDay(date, day.minimum, day.maximum, day.description)));
    return summary;
  }

  private static LocalDate dateOf(String timestamp) {
    if (timestamp == null || timestamp.length() < 10) {
      throw ExternalReplies.malformed(LABEL);
    }
    try {
      return LocalDate.parse(timestamp.substring(0, 10));
    } catch (DateTimeParseException malformed) {
      throw ExternalReplies.malformed(LABEL);
    }
  }

  private static String coordinate(double value) {
    return String.format(Locale.ROOT, "%.4f", value);
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private static String stripTrailingSlashes(String url) {
    String trimmed = url;
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }

  /** The place of the destination, from the geocoding reply. */
  private record Coordinates(double latitude, double longitude) {}

  /** Running figures for one day of the forecast. */
  private static final class DayAccumulator {

    private final String description;
    private double minimum = Double.POSITIVE_INFINITY;
    private double maximum = Double.NEGATIVE_INFINITY;

    DayAccumulator(String description) {
      this.description = description;
    }

    void add(double low, double high) {
      minimum = Math.min(minimum, low);
      maximum = Math.max(maximum, high);
    }
  }
}
