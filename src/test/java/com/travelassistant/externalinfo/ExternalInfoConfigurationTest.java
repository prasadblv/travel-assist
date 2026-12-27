package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;

import com.travelassistant.TestSecrets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring wiring for the online sources: every source is off by default, an enabled source without
 * its key stops the application, and an enabled source with its key starts (U5 startup rule).
 */
class ExternalInfoConfigurationTest {

  private static final String WEATHER_KEY = TestSecrets.get("test.credentials.openweather-api-key");

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(ExternalInfoConfiguration.class)
          .withBean(JsonMapper.class, () -> JsonMapper.builder().build());

  @Test
  void byDefaultEverySourceIsOffAndReportsItself() {
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          OnlineInfo online = context.getBean(OnlineInfo.class);

          Section weather =
              online.weatherFor("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));
          Section attractions = online.attractionsNear("Paris");
          Section hotels = online.hotelsFor("Paris", 4);

          assertThat(weather.unavailable()).isTrue();
          assertThat(weather.reason())
              .isEqualTo("OpenWeatherMap is not switched on for this environment.");
          assertThat(attractions.reason())
              .isEqualTo("Google Places is not switched on for this environment.");
          assertThat(hotels.reason())
              .isEqualTo("Hotel search is not switched on for this environment.");
        });
  }

  @Test
  void anEnabledSourceWithoutItsKeyStopsStartNamingTheVariable() {
    runner
        .withPropertyValues(
            "app.external.weather.enabled=true",
            "app.external.weather.base-url=https://api.openweathermap.org",
            "app.external.weather.timeout=3s")
        .run(
            context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                  .hasStackTraceContaining("OPENWEATHER_API_KEY");
            });
  }

  @Test
  void anEnabledSourceWithItsKeyStartsAndTheKeyIsNotPrinted() {
    runner
        .withPropertyValues(
            "app.external.weather.enabled=true",
            "app.external.weather.base-url=https://api.openweathermap.org",
            "app.external.weather.api-key=" + WEATHER_KEY,
            "app.external.weather.timeout=3s")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context.getBean(ExternalInfoProperties.class).toString())
                  .doesNotContain(WEATHER_KEY);
            });
  }
}
