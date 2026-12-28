package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Deterministic plain-message travel intent, destination, date, and duration extraction. */
class TripMessageParserTest {

  private static final LocalDate TODAY = LocalDate.of(2027, 2, 1);

  @Test
  void detectsTravelIntentFromKeywordsOrDestinationPhrases() {
    assertThat(TripMessageParser.isTravelIntent("Plan a 3-day trip to Kyoto")).isTrue();
    assertThat(TripMessageParser.isTravelIntent("Take me to Barcelona")).isTrue();
    assertThat(TripMessageParser.isTravelIntent("5 days in Rome")).isTrue();
    assertThat(TripMessageParser.isTravelIntent("Hello")).isFalse();
    assertThat(TripMessageParser.isTravelIntent("Tell me about Kanazawa")).isFalse();
    assertThat(TripMessageParser.isTravelIntent("Where should I go?")).isFalse();
    assertThat(TripMessageParser.isTravelIntent(null)).isFalse();
    assertThat(TripMessageParser.isTravelIntent("   ")).isFalse();
  }

  @Test
  void extractsSingleAndMultiWordDestinationsAndIgnoresMonths() {
    assertThat(TripMessageParser.destination("Plan a 3-day trip to Kyoto")).isEqualTo("Kyoto");
    assertThat(TripMessageParser.destination("Trip to New York in May")).isEqualTo("New York");
    assertThat(TripMessageParser.destination("Visit in April? No, trip to Kyoto"))
        .isEqualTo("Kyoto");
    assertThat(TripMessageParser.destination("Plan a trip to")).isNull();
    assertThat(TripMessageParser.destination("")).isNull();
  }

  @Test
  void buildsTripWithDurationFromTomorrowWhenNoExplicitDatesGiven() {
    TripRequest trip = TripMessageParser.toTrip("Plan a 3-day trip to Kyoto", TODAY);

    assertThat(trip.destination()).isEqualTo("Kyoto");
    assertThat(trip.startDate()).isEqualTo(LocalDate.of(2027, 2, 2));
    assertThat(trip.endDate()).isEqualTo(LocalDate.of(2027, 2, 4));
    assertThat(trip.constraints()).isEqualTo("Plan a 3-day trip to Kyoto");

    TripRequest fiveDays = TripMessageParser.toTrip("I want a 5 days holiday in Rome", TODAY);
    assertThat(fiveDays.endDate()).isEqualTo(LocalDate.of(2027, 2, 6));
  }

  @Test
  void explicitIsoDatesTakePrecedenceAndDefaultDurationIsThreeDays() {
    TripRequest explicit =
        TripMessageParser.toTrip("Trip to Paris from 2027-06-10 to 2027-06-14", TODAY);
    assertThat(explicit.startDate()).isEqualTo(LocalDate.of(2027, 6, 10));
    assertThat(explicit.endDate()).isEqualTo(LocalDate.of(2027, 6, 14));

    TripRequest singleDate = TripMessageParser.toTrip("Trip to Lyon on 2027-06-20", TODAY);
    assertThat(singleDate.startDate()).isEqualTo(LocalDate.of(2027, 6, 20));
    assertThat(singleDate.endDate()).isEqualTo(LocalDate.of(2027, 6, 22));

    TripRequest defaultDays = TripMessageParser.toTrip("Holiday to Nice", TODAY);
    assertThat(defaultDays.endDate())
        .isEqualTo(defaultDays.startDate().plusDays(TripMessageParser.DEFAULT_DURATION_DAYS - 1));

    TripRequest invalidCalendar = TripMessageParser.toTrip("Trip to Oslo 2027-02-30", TODAY);
    assertThat(invalidCalendar.destination()).isEqualTo("Oslo");
  }

  @Test
  void destinationlessTravelMessageLeavesDestinationNullForAskOnce() {
    TripRequest trip = TripMessageParser.toTrip("I want to plan a holiday", TODAY);
    assertThat(trip.destination()).isNull();
    assertThat(trip.startDate()).isEqualTo(TODAY.plusDays(1));
  }

  @Test
  void veryLongMessagesAreBoundedForConstraintsColumn() {
    String longText = "Trip to Kyoto with " + "a".repeat(600);
    TripRequest trip = TripMessageParser.toTrip(longText, TODAY);
    assertThat(trip.destination()).isEqualTo("Kyoto");
    assertThat(trip.constraints()).hasSize(TripValidator.MAX_CONSTRAINTS);
    assertThat(TripMessageParser.destination("to Kyoto and " + "x".repeat(130))).isNotNull();
  }
}
