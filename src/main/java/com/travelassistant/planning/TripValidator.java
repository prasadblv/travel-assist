package com.travelassistant.planning;

import java.time.temporal.ChronoUnit;

/**
 * Checks a chat request before anything is called or written (BR3.1 to BR3.5). Each refusal names
 * the field that failed. Text is stripped of surrounding space first.
 */
public final class TripValidator {

  /** The longest destination, in characters. */
  static final int MAX_DESTINATION = 120;

  /** The longest set of constraints, in characters. */
  static final int MAX_CONSTRAINTS = 500;

  /** The longest chat message, in characters. */
  static final int MAX_MESSAGE = 2000;

  /** The longest plan search text, in characters. */
  static final int MAX_QUERY = 200;

  /** The lowest hotel rating a traveller may ask for (open item 1). */
  static final int MIN_RATING = 1;

  /** The highest hotel rating a traveller may ask for (open item 1). */
  static final int MAX_RATING = 5;

  private TripValidator() {}

  /**
   * Checks a trip request.
   *
   * @param trip the trip as sent
   * @param maxDays the longest trip allowed, in days
   * @return the trip with its text stripped
   * @throws com.travelassistant.shared.ApiException NO_DESTINATION when the destination is blank;
   *     VALIDATION_FAILED naming the field otherwise
   */
  public static TripRequest trip(TripRequest trip, int maxDays) {
    String destination = strip(trip.destination());
    if (destination == null) {
      throw PlanningErrors.noDestination();
    }
    if (destination.length() > MAX_DESTINATION) {
      throw PlanningErrors.validation(
          "destination", "The destination is longer than " + MAX_DESTINATION + " characters.");
    }
    if (trip.startDate() == null) {
      throw PlanningErrors.validation("startDate", "Enter the first day of the trip.");
    }
    if (trip.endDate() == null) {
      throw PlanningErrors.validation("endDate", "Enter the last day of the trip.");
    }
    if (trip.endDate().isBefore(trip.startDate())) {
      throw PlanningErrors.validation("endDate", "The last day is before the first day.");
    }
    long days = ChronoUnit.DAYS.between(trip.startDate(), trip.endDate()) + 1;
    if (days > maxDays) {
      throw PlanningErrors.validation("endDate", "A trip can be at most " + maxDays + " days.");
    }
    String constraints = strip(trip.constraints());
    if (constraints != null && constraints.length() > MAX_CONSTRAINTS) {
      throw PlanningErrors.validation(
          "constraints", "The constraints are longer than " + MAX_CONSTRAINTS + " characters.");
    }
    return new TripRequest(destination, trip.startDate(), trip.endDate(), constraints);
  }

  /**
   * Returns the minimum hotel rating for a request.
   *
   * @param requested the rating sent, or null when none was sent
   * @param defaultRating the default when none was sent
   * @return the rating, from 1 to 5
   * @throws com.travelassistant.shared.ApiException VALIDATION_FAILED naming {@code
   *     minimumHotelRating} when it is outside 1 to 5
   */
  public static int rating(Integer requested, int defaultRating) {
    if (requested == null) {
      return defaultRating;
    }
    if (requested < MIN_RATING || requested > MAX_RATING) {
      throw PlanningErrors.validation(
          "minimumHotelRating",
          "The minimum hotel rating must be from " + MIN_RATING + " to " + MAX_RATING + ".");
    }
    return requested;
  }

  /**
   * Checks the message of a chat request.
   *
   * @param message the message as sent; may be null
   * @param required true when a message must be present (a chat message, not a trip)
   * @return the stripped message, or null when none was given and none is required
   * @throws com.travelassistant.shared.ApiException VALIDATION_FAILED naming {@code message}
   */
  public static String message(String message, boolean required) {
    String text = strip(message);
    if (text == null) {
      if (required) {
        throw PlanningErrors.validation("message", "Enter a message.");
      }
      return null;
    }
    if (text.length() > MAX_MESSAGE) {
      throw PlanningErrors.validation(
          "message", "The message is longer than " + MAX_MESSAGE + " characters.");
    }
    return text;
  }

  /**
   * Checks the text of a plan search.
   *
   * @param query the search text as sent
   * @return the stripped text
   * @throws com.travelassistant.shared.ApiException VALIDATION_FAILED naming {@code q}
   */
  public static String query(String query) {
    String text = strip(query);
    if (text == null) {
      throw PlanningErrors.validation("q", "Enter a destination or a constraint to search for.");
    }
    if (text.length() > MAX_QUERY) {
      throw PlanningErrors.validation(
          "q", "The search text is longer than " + MAX_QUERY + " characters.");
    }
    return text;
  }

  private static String strip(String value) {
    if (value == null) {
      return null;
    }
    String stripped = value.strip();
    return stripped.isEmpty() ? null : stripped;
  }
}
