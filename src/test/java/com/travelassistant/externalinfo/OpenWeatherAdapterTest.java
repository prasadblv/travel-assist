package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.travelassistant.TestSecrets;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

/** The OpenWeatherMap adapter: request shape, day summaries, and the stable failure codes. */
class OpenWeatherAdapterTest {

  private static final String KEY = TestSecrets.get("test.credentials.openweather-api-key");
  private static final JsonMapper MAPPER = JsonMapper.builder().build();
  private static final Duration TIMEOUT = Duration.ofSeconds(3);
  private static final String GEOCODE = "/geo/1.0/direct";
  private static final String FORECAST = "/data/2.5/forecast";
  private static final String PARIS =
      "[{\"name\":\"Paris\",\"lat\":48.8534,\"lon\":2.3488,\"country\":\"FR\"}]";
  private static final String FORECAST_REPLY =
      """
      {"cod":"200","list":[
        {"dt_txt":"2026-01-02 09:00:00","main":{"temp_min":2.5,"temp_max":6.0},"weather":[{"description":"light rain"}]},
        {"dt_txt":"2026-01-02 12:00:00","main":{"temp_min":3.0,"temp_max":8.5},"weather":[{"description":"clouds"}]},
        {"dt_txt":"2026-01-03 09:00:00","main":{"temp_min":1.0,"temp_max":4.0},"weather":[{"description":"clear sky"}]},
        {"dt_txt":"2026-01-06 09:00:00","main":{"temp_min":9.0,"temp_max":12.0},"weather":[{"description":"sun"}]}
      ]}
      """;

  private final Logger transportLog = (Logger) LoggerFactory.getLogger(ExternalHttpTransport.class);
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private ExternalStub stub;
  private OpenWeatherAdapter adapter;

  @BeforeEach
  void startStub() throws IOException {
    stub = new ExternalStub();
    adapter =
        new OpenWeatherAdapter(stub.baseUrl(""), KEY, TIMEOUT, MAPPER, new ExternalHttpTransport());
    appender.start();
    transportLog.addAppender(appender);
  }

  @AfterEach
  void stopStub() {
    transportLog.detachAppender(appender);
    stub.close();
  }

  @Test
  void theDestinationIsLocatedThenTheMetricForecastIsRequested() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(FORECAST, 200, FORECAST_REPLY);

    adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));

    assertThat(stub.lastFor(GEOCODE).query()).contains("q=Paris", "limit=1", "appid=" + KEY);
    String forecastQuery = stub.lastFor(FORECAST).query();
    assertThat(forecastQuery).contains("lat=48.8534", "lon=2.3488", "units=metric", "appid=" + KEY);
  }

  @Test
  void aDestinationWithSpacesIsEncodedInTheQuery() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(FORECAST, 200, "{\"list\":[]}");

    adapter.forecast("Ho Chi Minh City", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));

    assertThat(stub.lastFor(GEOCODE).query()).contains("q=Ho+Chi+Minh+City");
  }

  @Test
  void stepsAreSummarisedPerDayInsideTheTripWindow() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(FORECAST, 200, FORECAST_REPLY);

    List<WeatherDay> days =
        adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));

    assertThat(days)
        .containsExactly(
            new WeatherDay(LocalDate.of(2026, 1, 2), 2.5, 8.5, "light rain"),
            new WeatherDay(LocalDate.of(2026, 1, 3), 1.0, 4.0, "clear sky"));
  }

  @Test
  void aWindowBeyondTheCoveredDaysReturnsOnlyTheCoveredOnes() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(FORECAST, 200, FORECAST_REPLY);

    List<WeatherDay> days =
        adapter.forecast("Paris", LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 20));

    assertThat(days).containsExactly(new WeatherDay(LocalDate.of(2026, 1, 6), 9.0, 12.0, "sun"));
  }

  @Test
  void aDestinationThatCannotBeLocatedIsNotLocated() {
    stub.answer(GEOCODE, 200, "[]");

    assertThatThrownBy(
            () -> adapter.forecast("Nowhere", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure -> assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.NOT_LOCATED));
  }

  @Test
  void aRefusedKeyIsRejected() {
    stub.answer(GEOCODE, 401, "{}");

    assertThatThrownBy(
            () -> adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_REJECTED));
  }

  @Test
  void aForecastWithoutAStepListIsUnavailable() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(FORECAST, 200, "{\"cod\":\"200\"}");

    assertThatThrownBy(
            () -> adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
  }

  @Test
  void aStepWithAnUnreadableTimestampIsUnavailable() {
    stub.answer(GEOCODE, 200, PARIS);
    stub.answer(
        FORECAST,
        200,
        "{\"list\":[{\"dt_txt\":\"soon\",\"main\":{\"temp_min\":1,\"temp_max\":2}}]}");

    assertThatThrownBy(
            () -> adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
  }

  @Test
  void theKeyNeverReachesTheLogEvenOnAFailedCall() {
    stub.answer(GEOCODE, 503, "{}");

    assertThatThrownBy(
            () -> adapter.forecast("Paris", LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)))
        .isInstanceOf(ExternalInfoException.class);

    List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    assertThat(lines).isNotEmpty().allSatisfy(line -> assertThat(line).doesNotContain(KEY));
  }
}
