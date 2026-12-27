package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The online-information rules: the data each section carries, the hotel rating filter, and the
 * fallback to an unavailable section when a source fails (US5.1 to US5.4).
 */
class OnlineInfoServiceTest {

  private static final LocalDate START = LocalDate.of(2026, 1, 2);
  private static final LocalDate END = LocalDate.of(2026, 1, 3);
  private static final List<WeatherDay> FORECAST =
      List.of(new WeatherDay(START, 2.5, 8.5, "light rain"));
  private static final List<HotelOffer> HOTELS =
      List.of(
          new HotelOffer("Grand Hotel", 5.0),
          new HotelOffer("Plain Inn", 3.0),
          new HotelOffer("Unrated Lodge", null),
          new HotelOffer("Good Stay", 4.0));
  private static final List<Attraction> ATTRACTIONS =
      List.of(new Attraction("Louvre Museum", "Rue de Rivoli"));

  private static WeatherSource weatherOk() {
    return (destination, startDate, endDate) -> FORECAST;
  }

  private static HotelSource hotelsOk() {
    return city -> HOTELS;
  }

  private static AttractionSource attractionsOk() {
    return destination -> ATTRACTIONS;
  }

  private static WeatherSource weatherFails(ExternalInfoErrorCode code) {
    return (destination, startDate, endDate) -> {
      throw new ExternalInfoException(code, "OpenWeatherMap failed.");
    };
  }

  private static HotelSource hotelsFail(ExternalInfoErrorCode code) {
    return city -> {
      throw new ExternalInfoException(code, "Hotel search failed.");
    };
  }

  private static AttractionSource attractionsFail(ExternalInfoErrorCode code) {
    return destination -> {
      throw new ExternalInfoException(code, "Google Places failed.");
    };
  }

  private static OnlineInfoService service(
      WeatherSource weather, HotelSource hotels, AttractionSource attractions) {
    return new OnlineInfoService(weather, hotels, attractions);
  }

  /** Reads a list of entries from a section; the service always stores it as such. */
  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> entries(Section section, String key) {
    return (List<Map<String, Object>>) section.data().get(key);
  }

  @Test
  void weatherCarriesTheDaySummariesAndTheUnit() {
    Section weather =
        service(weatherOk(), hotelsOk(), attractionsOk()).weatherFor("Paris", START, END);

    assertThat(weather.unavailable()).isFalse();
    assertThat(weather.data())
        .containsEntry("source", "OpenWeatherMap")
        .containsEntry("unit", "celsius")
        .doesNotContainKey("note");
    assertThat(entries(weather, "days")).hasSize(1);
  }

  @Test
  void aTripWithNoCoveredDayCarriesANoteNotAnError() {
    WeatherSource none = (destination, startDate, endDate) -> List.of();

    Section empty = service(none, hotelsOk(), attractionsOk()).weatherFor("Paris", START, END);

    assertThat(empty.unavailable()).isFalse();
    assertThat(empty.data()).containsEntry("note", OnlineInfoService.NO_FORECAST_NOTE);
  }

  @Test
  void hotelsAtOrAboveTheMinimumAreListedAndUnratedOnesLeftOut() {
    Section hotels = service(weatherOk(), hotelsOk(), attractionsOk()).hotelsFor("Paris", 4);

    assertThat(hotels.unavailable()).isFalse();
    assertThat(hotels.noneAtRating()).isNull();
    assertThat(entries(hotels, "hotels"))
        .containsExactly(
            Map.of("name", "Grand Hotel", "rating", 5.0),
            Map.of("name", "Good Stay", "rating", 4.0));
  }

  @Test
  void whenNoHotelMeetsTheMinimumTheNoneAtRatingMessageSaysSo() {
    HotelSource lowRated = city -> List.of(new HotelOffer("Plain Inn", 3.0));

    Section none = service(weatherOk(), lowRated, attractionsOk()).hotelsFor("Lyon", 5);

    assertThat(none.unavailable()).isFalse();
    assertThat(none.noneAtRating()).isEqualTo("No hotel in Lyon is rated 5 stars or higher.");
    assertThat(entries(none, "hotels")).isEmpty();
  }

  @Test
  void aFailingWeatherSourceLeavesHotelsAndAttractionsFilled() {
    OnlineInfoService service =
        service(weatherFails(ExternalInfoErrorCode.EXTERNAL_TIMEOUT), hotelsOk(), attractionsOk());

    Section weather = service.weatherFor("Paris", START, END);
    Section hotels = service.hotelsFor("Paris", 4);
    Section attractions = service.attractionsNear("Paris");

    assertThat(weather.unavailable()).isTrue();
    assertThat(weather.reason()).isEqualTo("OpenWeatherMap did not answer in time.");
    assertThat(hotels.unavailable()).isFalse();
    assertThat(attractions.unavailable()).isFalse();
  }

  @Test
  void aFailingHotelSourceLeavesWeatherAndAttractionsFilled() {
    OnlineInfoService service =
        service(
            weatherOk(), hotelsFail(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE), attractionsOk());

    assertThat(service.hotelsFor("Paris", 4).unavailable()).isTrue();
    assertThat(service.hotelsFor("Paris", 4).reason())
        .isEqualTo("Hotel search is unavailable right now.");
    assertThat(service.weatherFor("Paris", START, END).unavailable()).isFalse();
    assertThat(service.attractionsNear("Paris").unavailable()).isFalse();
  }

  @Test
  void aFailingAttractionSourceLeavesWeatherAndHotelsFilled() {
    OnlineInfoService service =
        service(weatherOk(), hotelsOk(), attractionsFail(ExternalInfoErrorCode.EXTERNAL_REJECTED));

    Section attractions = service.attractionsNear("Paris");

    assertThat(attractions.unavailable()).isTrue();
    assertThat(attractions.reason())
        .isEqualTo(
            "Google Places refused the request. An administrator should check its settings.");
    assertThat(service.weatherFor("Paris", START, END).unavailable()).isFalse();
    assertThat(service.hotelsFor("Paris", 4).unavailable()).isFalse();
  }

  @Test
  void whenAllThreeSourcesFailEachSectionIsUnavailableAndNothingIsThrown() {
    OnlineInfoService service =
        service(
            weatherFails(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE),
            hotelsFail(ExternalInfoErrorCode.EXTERNAL_TIMEOUT),
            attractionsFail(ExternalInfoErrorCode.NOT_LOCATED));

    assertThat(service.weatherFor("Paris", START, END).unavailable()).isTrue();
    assertThat(service.hotelsFor("Paris", 4).unavailable()).isTrue();
    Section attractions = service.attractionsNear("Paris");
    assertThat(attractions.unavailable()).isTrue();
    assertThat(attractions.reason()).isEqualTo("Google Places could not find the destination.");
  }

  @Test
  void aSourceThatIsNotSwitchedOnGivesItsOwnReason() {
    WeatherSource off =
        (destination, startDate, endDate) -> {
          throw new ExternalInfoException(
              ExternalInfoErrorCode.NOT_CONNECTED,
              "OpenWeatherMap is not switched on for this environment.");
        };

    Section weather = service(off, hotelsOk(), attractionsOk()).weatherFor("Paris", START, END);

    assertThat(weather.unavailable()).isTrue();
    assertThat(weather.reason())
        .isEqualTo("OpenWeatherMap is not switched on for this environment.");
  }

  @Test
  void anUnexpectedFailureBecomesUnavailableWithoutEchoingItsMessage() {
    HotelSource broken =
        city -> {
          throw new IllegalStateException("token=secret-value");
        };

    Section hotels = service(weatherOk(), broken, attractionsOk()).hotelsFor("Paris", 4);

    assertThat(hotels.unavailable()).isTrue();
    assertThat(hotels.reason()).isEqualTo("Hotel search failed unexpectedly.");
    assertThat(hotels.reason()).doesNotContain("secret-value");
  }

  @Test
  void theCallerIsRefusedForABadRatingABlankDestinationOrReversedDates() {
    OnlineInfoService service = service(weatherOk(), hotelsOk(), attractionsOk());

    assertThatThrownBy(() -> service.hotelsFor("Paris", 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("between 1 and 5");
    assertThatThrownBy(() -> service.hotelsFor("Paris", 6))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.attractionsNear(" "))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("destination");
    assertThatThrownBy(() -> service.weatherFor("Paris", END, START))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("endDate");
  }

  @Test
  void anEmptyAttractionListCarriesANoteNotAnError() {
    AttractionSource none = destination -> List.of();

    Section attractions = service(weatherOk(), hotelsOk(), none).attractionsNear("Paris");

    assertThat(attractions.unavailable()).isFalse();
    assertThat(attractions.data()).containsEntry("note", OnlineInfoService.NO_ATTRACTION_NOTE);
  }
}
