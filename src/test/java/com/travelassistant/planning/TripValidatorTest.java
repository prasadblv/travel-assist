package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.shared.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Validation rules of trip requests, hotel ratings, messages, and search text (BR2.2, BR2.12). */
class TripValidatorTest {

  private static final LocalDate START = LocalDate.of(2027, 3, 1);

  private final TripRequest valid =
      new TripRequest("  Kyoto  ", START, START.plusDays(4), " slow ");

  @Test
  void stripsTripTextAndKeepsDates() {
    TripRequest checked = TripValidator.trip(valid, 30);

    assertThat(checked.destination()).isEqualTo("Kyoto");
    assertThat(checked.constraints()).isEqualTo("slow");
    assertThat(checked.startDate()).isEqualTo(START);
  }

  @Test
  void refusesBlankOrNullDestinationWithNoDestination() {
    for (String destination : new String[] {null, "", "   "}) {
      assertThatThrownBy(
              () -> TripValidator.trip(new TripRequest(destination, START, START, null), 30))
          .isInstanceOfSatisfying(
              ApiException.class,
              refusal -> {
                assertThat(refusal.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(refusal.getCode()).isEqualTo("NO_DESTINATION");
                assertThat(refusal.getField()).isEqualTo("destination");
              });
    }
  }

  @Test
  void refusesInvalidDatesLengthsAndConstraints() {
    assertFieldError(
        () -> TripValidator.trip(new TripRequest("A".repeat(121), START, START, null), 30),
        "destination");
    assertFieldError(
        () -> TripValidator.trip(new TripRequest("Kyoto", null, START, null), 30), "startDate");
    assertFieldError(
        () -> TripValidator.trip(new TripRequest("Kyoto", START, null, null), 30), "endDate");
    assertFieldError(
        () -> TripValidator.trip(new TripRequest("Kyoto", START, START.minusDays(1), null), 30),
        "endDate");
    assertFieldError(
        () ->
            TripValidator.trip(new TripRequest("Kyoto", START, START.plusDays(5), null), 5 + 1 - 1),
        "endDate");
    assertFieldError(
        () -> TripValidator.trip(new TripRequest("Kyoto", START, START, "x".repeat(501)), 30),
        "constraints");
  }

  @Test
  void hotelRatingDefaultsToFourAndAllowsOneToFive() {
    assertThat(TripValidator.rating(null, 4)).isEqualTo(4);
    assertThat(TripValidator.rating(1, 4)).isEqualTo(1);
    assertThat(TripValidator.rating(5, 4)).isEqualTo(5);
    assertFieldError(() -> TripValidator.rating(0, 4), "minimumHotelRating");
    assertFieldError(() -> TripValidator.rating(6, 4), "minimumHotelRating");
  }

  @Test
  void messageRulesCoverOptionalRequiredAndLength() {
    assertThat(TripValidator.message("  hi  ", true)).isEqualTo("hi");
    assertThat(TripValidator.message("  ", false)).isNull();
    assertThat(TripValidator.message(null, false)).isNull();
    assertFieldError(() -> TripValidator.message("  ", true), "message");
    assertFieldError(() -> TripValidator.message(null, true), "message");
    assertFieldError(() -> TripValidator.message("x".repeat(2001), true), "message");
  }

  @Test
  void queryRulesRequireNonBlankBoundedText() {
    assertThat(TripValidator.query("  Rome  ")).isEqualTo("Rome");
    assertFieldError(() -> TripValidator.query(" "), "q");
    assertFieldError(() -> TripValidator.query(null), "q");
    assertFieldError(() -> TripValidator.query("x".repeat(201)), "q");
  }

  private static void assertFieldError(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
              assertThat(refusal.getCode()).isEqualTo("VALIDATION_FAILED");
              assertThat(refusal.getField()).isEqualTo(field);
            });
  }
}
