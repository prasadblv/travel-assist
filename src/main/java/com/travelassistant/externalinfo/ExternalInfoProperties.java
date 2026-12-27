package com.travelassistant.externalinfo;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration under {@code app.external} (U5, BR5.x). Each online source has its own block, its
 * own timeout, and its own API key from an environment variable, never from source. A source that
 * is not switched on is never called and reports itself as unavailable.
 *
 * @param weather OpenWeatherMap settings (FR5.1)
 * @param attractions Google Places settings (FR5.3)
 * @param hotels hotel source settings (FR5.2)
 */
@ConfigurationProperties(prefix = "app.external")
public record ExternalInfoProperties(Weather weather, Attractions attractions, Hotels hotels) {

  /**
   * OpenWeatherMap settings.
   *
   * @param enabled whether the weather source is switched on
   * @param baseUrl the absolute base URL, for example {@code https://api.openweathermap.org}
   * @param apiKey the API key; read from {@code OPENWEATHER_API_KEY}, never logged
   * @param timeout the time allowed for one call
   */
  public record Weather(boolean enabled, String baseUrl, String apiKey, Duration timeout) {

    /**
     * Prints the settings without the API key.
     *
     * @return a safe summary
     */
    @Override
    public String toString() {
      return "Weather[enabled="
          + enabled
          + ", baseUrl="
          + baseUrl
          + ", apiKey=<redacted>, timeout="
          + timeout
          + "]";
    }
  }

  /**
   * Google Places settings.
   *
   * @param enabled whether the attraction source is switched on
   * @param baseUrl the absolute base URL, for example {@code https://places.googleapis.com/v1}
   * @param apiKey the API key; read from {@code GOOGLE_PLACES_API_KEY}, never logged
   * @param timeout the time allowed for one call
   * @param searchRadiusMetres the search radius around the destination, from 1 to 50,000
   * @param maxResults the most attractions returned, from 1 to 20
   */
  public record Attractions(
      boolean enabled,
      String baseUrl,
      String apiKey,
      Duration timeout,
      Integer searchRadiusMetres,
      Integer maxResults) {

    /**
     * Prints the settings without the API key.
     *
     * @return a safe summary
     */
    @Override
    public String toString() {
      return "Attractions[enabled="
          + enabled
          + ", baseUrl="
          + baseUrl
          + ", apiKey=<redacted>, timeout="
          + timeout
          + ", searchRadiusMetres="
          + searchRadiusMetres
          + ", maxResults="
          + maxResults
          + "]";
    }
  }

  /**
   * Hotel source settings. The provider is {@code none} (default, no hotel source is connected) or
   * {@code booking} (Booking.com; its adapter is not yet connected, open item 3).
   *
   * @param provider none or booking
   * @param apiKey the Booking.com key; read from {@code BOOKING_API_KEY}, never logged
   * @param timeout the time allowed for one call
   */
  public record Hotels(String provider, String apiKey, Duration timeout) {

    /**
     * Prints the settings without the API key.
     *
     * @return a safe summary
     */
    @Override
    public String toString() {
      return "Hotels[provider=" + provider + ", apiKey=<redacted>, timeout=" + timeout + "]";
    }
  }
}
