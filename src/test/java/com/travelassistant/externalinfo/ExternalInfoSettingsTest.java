package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import com.travelassistant.externalinfo.ExternalInfoProperties.Attractions;
import com.travelassistant.externalinfo.ExternalInfoProperties.Hotels;
import com.travelassistant.externalinfo.ExternalInfoProperties.Weather;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Startup refusals for the online sources (U5). Each refusal names the setting and the variable,
 * never a key value, and a source that is off needs nothing.
 */
class ExternalInfoSettingsTest {

  private static final String WEATHER_KEY = TestSecrets.get("test.credentials.openweather-api-key");
  private static final String PLACES_KEY =
      TestSecrets.get("test.credentials.google-places-api-key");
  private static final String BOOKING_KEY = TestSecrets.get("test.credentials.booking-api-key");
  private static final Duration TIMEOUT = Duration.ofSeconds(3);

  private static ExternalInfoProperties all(
      Weather weather, Attractions attractions, Hotels hotels) {
    return new ExternalInfoProperties(weather, attractions, hotels);
  }

  private static Weather weather(boolean enabled, String key) {
    return new Weather(enabled, "https://api.openweathermap.org", key, TIMEOUT);
  }

  private static Attractions attractions(boolean enabled, String key, int radius, int maxResults) {
    return new Attractions(
        enabled, "https://places.googleapis.com/v1", key, TIMEOUT, radius, maxResults);
  }

  @Test
  void withEverySourceOffNothingIsRequired() {
    assertThatCode(
            () ->
                ExternalInfoSettings.validate(
                    all(
                        weather(false, ""),
                        attractions(false, "", 0, 0),
                        new Hotels(null, null, null))))
        .doesNotThrowAnyException();
    assertThatCode(() -> ExternalInfoSettings.validate(all(null, null, null)))
        .doesNotThrowAnyException();
  }

  @Test
  void anEnabledWeatherSourceWithoutItsKeyStopsStartNamingTheVariable() {
    assertThatThrownBy(() -> ExternalInfoSettings.validate(all(weather(true, " "), null, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.external.weather.api-key")
        .hasMessageContaining("OPENWEATHER_API_KEY")
        .hasMessageContaining("will not start");
  }

  @Test
  void anEnabledAttractionSourceWithoutItsKeyStopsStartNamingTheVariable() {
    assertThatThrownBy(
            () -> ExternalInfoSettings.validate(all(null, attractions(true, "", 25_000, 10), null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("GOOGLE_PLACES_API_KEY");
  }

  @Test
  void theBookingProviderWithoutItsKeyStopsStartNamingTheVariable() {
    assertThatThrownBy(
            () ->
                ExternalInfoSettings.validate(all(null, null, new Hotels("booking", "", TIMEOUT))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("BOOKING_API_KEY");
  }

  @Test
  void anUnknownHotelProviderStopsStartAndTheProviderIsNormalisedWhenKnown() {
    assertThatThrownBy(
            () -> ExternalInfoSettings.validate(all(null, null, new Hotels("expedia", null, null))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.external.hotels.provider")
        .hasMessageContaining("expedia");
    assertThat(ExternalInfoSettings.hotelProvider(new Hotels("  BOOKING ", BOOKING_KEY, TIMEOUT)))
        .isEqualTo("booking");
    assertThat(ExternalInfoSettings.hotelProvider(new Hotels(" ", null, null))).isEqualTo("none");
  }

  @Test
  void aRelativeBaseUrlStopsStart() {
    Weather relative = new Weather(true, "/openweather", WEATHER_KEY, TIMEOUT);

    assertThatThrownBy(() -> ExternalInfoSettings.validate(all(relative, null, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("base-url must be an absolute URL");
  }

  @Test
  void aNonPositiveTimeoutStopsStart() {
    Weather noTimeout =
        new Weather(true, "https://api.openweathermap.org", WEATHER_KEY, Duration.ZERO);

    assertThatThrownBy(() -> ExternalInfoSettings.validate(all(noTimeout, null, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("timeout must be positive");
  }

  @Test
  void theAttractionLimitsOutsideTheProviderRangeStopStart() {
    assertThatThrownBy(
            () ->
                ExternalInfoSettings.validate(
                    all(null, attractions(true, PLACES_KEY, 25_000, 21), null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("max-results must be between 1 and 20");
    assertThatThrownBy(
            () ->
                ExternalInfoSettings.validate(
                    all(null, attractions(true, PLACES_KEY, 0, 10), null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("search-radius-metres must be between 1 and 50000");
  }

  @Test
  void aCompleteEnabledSourceStarts() {
    assertThatCode(
            () ->
                ExternalInfoSettings.validate(
                    all(
                        weather(true, WEATHER_KEY),
                        attractions(true, PLACES_KEY, 25_000, 10),
                        new Hotels("booking", BOOKING_KEY, TIMEOUT))))
        .doesNotThrowAnyException();
  }

  @Test
  void thePropertiesPrintTheKeysRedacted() {
    ExternalInfoProperties properties =
        all(
            weather(true, WEATHER_KEY),
            attractions(true, PLACES_KEY, 25_000, 10),
            new Hotels("booking", BOOKING_KEY, TIMEOUT));

    String printed = properties.toString();

    assertThat(printed)
        .contains("apiKey=<redacted>")
        .doesNotContain(WEATHER_KEY, PLACES_KEY, BOOKING_KEY);
  }
}
