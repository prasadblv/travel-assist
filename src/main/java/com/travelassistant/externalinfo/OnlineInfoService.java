package com.travelassistant.externalinfo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The online-information service (contract C8). It calls one source per kind of information and
 * turns each outcome into a {@link Section}: data, a none-at-rating message, or unavailable with a
 * reason. A source failure never reaches the caller (US5.4, FR5.4), so each source fails
 * independently and the others still fill their sections (AC5.4.1 to AC5.4.4).
 */
public final class OnlineInfoService implements OnlineInfo {

  private static final Logger LOG = LoggerFactory.getLogger(OnlineInfoService.class);

  /** The label used for hotel reasons that are not about one provider. */
  static final String HOTEL_LABEL = "Hotel search";

  /** The label used for the weather source. */
  static final String WEATHER_LABEL = OpenWeatherAdapter.LABEL;

  /** The label used for the attraction source. */
  static final String ATTRACTION_LABEL = GooglePlacesAdapter.LABEL;

  /** The lowest star rating a hotel filter accepts (AC5.2.1). */
  static final int MIN_RATING = 1;

  /** The highest star rating a hotel filter accepts (AC5.2.1). */
  static final int MAX_RATING = 5;

  /** Shown when the forecast does not cover the trip (the provider covers five days). */
  static final String NO_FORECAST_NOTE =
      "No forecast is available for these dates yet. The forecast covers the next five days.";

  /** Shown when no attraction is found near the destination. */
  static final String NO_ATTRACTION_NOTE = "No attractions were found near this destination.";

  private final WeatherSource weather;
  private final HotelSource hotels;
  private final AttractionSource attractions;

  /**
   * Creates the service over its three sources.
   *
   * @param weather the weather source
   * @param hotels the hotel source
   * @param attractions the attraction source
   */
  public OnlineInfoService(
      WeatherSource weather, HotelSource hotels, AttractionSource attractions) {
    this.weather = Objects.requireNonNull(weather, "weather");
    this.hotels = Objects.requireNonNull(hotels, "hotels");
    this.attractions = Objects.requireNonNull(attractions, "attractions");
  }

  @Override
  public Section weatherFor(String destination, LocalDate startDate, LocalDate endDate) {
    String place = requireText(destination, "destination");
    Objects.requireNonNull(startDate, "startDate");
    Objects.requireNonNull(endDate, "endDate");
    if (endDate.isBefore(startDate)) {
      throw new IllegalArgumentException("endDate must not be before startDate.");
    }
    try {
      List<WeatherDay> days = weather.forecast(place, startDate, endDate);
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("source", WEATHER_LABEL);
      data.put("unit", "celsius");
      List<Map<String, Object>> summaries = new ArrayList<>(days.size());
      days.forEach(day -> summaries.add(daySummary(day)));
      data.put("days", summaries);
      if (days.isEmpty()) {
        data.put("note", NO_FORECAST_NOTE);
      }
      return Section.available(data);
    } catch (ExternalInfoException failure) {
      return Section.unavailable(reasonFor(failure, WEATHER_LABEL));
    } catch (RuntimeException unexpected) {
      return unexpectedFailure(WEATHER_LABEL, unexpected);
    }
  }

  @Override
  public Section hotelsFor(String city, int minimumRating) {
    String place = requireText(city, "city");
    if (minimumRating < MIN_RATING || minimumRating > MAX_RATING) {
      throw new IllegalArgumentException(
          "minimumRating must be between " + MIN_RATING + " and " + MAX_RATING + ".");
    }
    try {
      // An unrated hotel cannot be shown to meet a minimum, so it is left out (AC5.2.1).
      List<HotelOffer> rated =
          hotels.search(place).stream()
              .filter(hotel -> hotel.rating() != null && hotel.rating() >= minimumRating)
              .toList();
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("source", HOTEL_LABEL);
      data.put("city", place);
      data.put("minimumRating", minimumRating);
      List<Map<String, Object>> entries = new ArrayList<>(rated.size());
      rated.forEach(hotel -> entries.add(hotelEntry(hotel)));
      data.put("hotels", entries);
      if (rated.isEmpty()) {
        return Section.noneAtRating(
            data, "No hotel in " + place + " is rated " + minimumRating + " stars or higher.");
      }
      return Section.available(data);
    } catch (ExternalInfoException failure) {
      return Section.unavailable(reasonFor(failure, HOTEL_LABEL));
    } catch (RuntimeException unexpected) {
      return unexpectedFailure(HOTEL_LABEL, unexpected);
    }
  }

  @Override
  public Section attractionsNear(String destination) {
    String place = requireText(destination, "destination");
    try {
      List<Attraction> found = attractions.nearby(place);
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("source", ATTRACTION_LABEL);
      data.put("destination", place);
      List<Map<String, Object>> entries = new ArrayList<>(found.size());
      found.forEach(attraction -> entries.add(attractionEntry(attraction)));
      data.put("attractions", entries);
      if (found.isEmpty()) {
        data.put("note", NO_ATTRACTION_NOTE);
      }
      return Section.available(data);
    } catch (ExternalInfoException failure) {
      return Section.unavailable(reasonFor(failure, ATTRACTION_LABEL));
    } catch (RuntimeException unexpected) {
      return unexpectedFailure(ATTRACTION_LABEL, unexpected);
    }
  }

  /**
   * Turns a source failure into the reason a traveller reads. A not-connected source gives its own
   * message, which states the reason (for example, open item 3); the others name the source.
   */
  static String reasonFor(ExternalInfoException failure, String label) {
    return switch (failure.code()) {
      case EXTERNAL_TIMEOUT -> label + " did not answer in time.";
      case EXTERNAL_UNAVAILABLE -> label + " is unavailable right now.";
      case EXTERNAL_REJECTED ->
          label + " refused the request. An administrator should check its settings.";
      case NOT_LOCATED -> label + " could not find the destination.";
      case NOT_CONNECTED -> failure.getMessage();
    };
  }

  private static Section unexpectedFailure(String label, RuntimeException unexpected) {
    // The exception message is not logged: it could echo a request or a key.
    LOG.warn(
        "online source failed unexpectedly: source={} error={}",
        label,
        unexpected.getClass().getSimpleName());
    return Section.unavailable(label + " failed unexpectedly.");
  }

  private static String requireText(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank.");
    }
    return value.trim();
  }

  private static Map<String, Object> daySummary(WeatherDay day) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("date", day.date().toString());
    entry.put("minC", day.minCelsius());
    entry.put("maxC", day.maxCelsius());
    entry.put("description", day.description());
    return entry;
  }

  private static Map<String, Object> hotelEntry(HotelOffer hotel) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("name", hotel.name());
    entry.put("rating", hotel.rating());
    return entry;
  }

  private static Map<String, Object> attractionEntry(Attraction attraction) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("name", attraction.name());
    entry.put("address", attraction.address());
    return entry;
  }
}
