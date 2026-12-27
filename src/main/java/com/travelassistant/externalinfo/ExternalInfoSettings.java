package com.travelassistant.externalinfo;

import com.travelassistant.externalinfo.ExternalInfoProperties.Attractions;
import com.travelassistant.externalinfo.ExternalInfoProperties.Hotels;
import com.travelassistant.externalinfo.ExternalInfoProperties.Weather;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;

/**
 * Startup checks for the online sources (U5, BR5.x). An enabled source needs its key, an absolute
 * base URL, a positive timeout, and valid limits; otherwise the application does not start. A
 * disabled source needs nothing. Messages name the setting and the variable, never the key value.
 */
public final class ExternalInfoSettings {

  /** The hotel provider when none is named. */
  public static final String HOTELS_NONE = "none";

  /** The Booking.com hotel provider (not yet connected; open item 3). */
  public static final String HOTELS_BOOKING = "booking";

  static final int MAX_RESULTS = 20;
  static final int MAX_RADIUS_METRES = 50_000;

  private ExternalInfoSettings() {}

  /**
   * Checks every source and refuses start on the first unusable setting.
   *
   * @param properties the {@code app.external} settings
   * @throws IllegalStateException when an enabled source or the hotel provider is unusable
   */
  public static void validate(ExternalInfoProperties properties) {
    Weather weather = properties.weather();
    if (weather != null && weather.enabled()) {
      requireSource(
          "app.external.weather",
          "OPENWEATHER_API_KEY",
          weather.baseUrl(),
          weather.apiKey(),
          weather.timeout());
    }
    Attractions attractions = properties.attractions();
    if (attractions != null && attractions.enabled()) {
      requireSource(
          "app.external.attractions",
          "GOOGLE_PLACES_API_KEY",
          attractions.baseUrl(),
          attractions.apiKey(),
          attractions.timeout());
      requireRange(
          "app.external.attractions.search-radius-metres",
          attractions.searchRadiusMetres(),
          1,
          MAX_RADIUS_METRES);
      requireRange(
          "app.external.attractions.max-results", attractions.maxResults(), 1, MAX_RESULTS);
    }
    Hotels hotels = properties.hotels();
    String provider = hotelProvider(hotels);
    if (HOTELS_BOOKING.equals(provider)) {
      requireKey("app.external.hotels", "BOOKING_API_KEY", hotels.apiKey());
      requireTimeout("app.external.hotels", hotels.timeout());
    } else if (!HOTELS_NONE.equals(provider)) {
      throw new IllegalStateException(
          "app.external.hotels.provider must be none or booking; got '"
              + provider
              + "'. The application will not start.");
    }
  }

  /**
   * Returns the normalised hotel provider, {@code none} when unset.
   *
   * @param hotels the hotel settings, possibly absent
   * @return none, booking, or the unknown name as configured
   */
  static String hotelProvider(Hotels hotels) {
    if (hotels == null || hotels.provider() == null || hotels.provider().isBlank()) {
      return HOTELS_NONE;
    }
    return hotels.provider().trim().toLowerCase(Locale.ROOT);
  }

  private static void requireSource(
      String prefix, String variable, String baseUrl, String apiKey, Duration timeout) {
    requireKey(prefix, variable, apiKey);
    if (baseUrl == null || baseUrl.isBlank() || !isAbsolute(baseUrl)) {
      throw new IllegalStateException(
          prefix + ".base-url must be an absolute URL. The application will not start.");
    }
    requireTimeout(prefix, timeout);
  }

  private static void requireKey(String prefix, String variable, String apiKey) {
    if (apiKey == null || apiKey.isBlank()) {
      throw new IllegalStateException(
          prefix
              + ".api-key is empty; set "
              + variable
              + " to switch this source on. The application will not start.");
    }
  }

  private static void requireTimeout(String prefix, Duration timeout) {
    if (timeout == null || timeout.isZero() || timeout.isNegative()) {
      throw new IllegalStateException(
          prefix + ".timeout must be positive. The application will not start.");
    }
  }

  private static void requireRange(String setting, Integer value, int min, int max) {
    if (value == null || value < min || value > max) {
      throw new IllegalStateException(
          setting
              + " must be between "
              + min
              + " and "
              + max
              + ". The application will not start.");
    }
  }

  private static boolean isAbsolute(String value) {
    try {
      return URI.create(value).isAbsolute();
    } catch (IllegalArgumentException malformed) {
      return false;
    }
  }
}
