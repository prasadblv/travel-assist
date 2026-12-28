package com.travelassistant.planning;

import java.time.LocalDate;

/**
 * Request body to create a plan directly (POST /api/v1/travel/plans). Chat plan requests use {@link
 * ChatMessageRequest}; both are checked by {@link TripValidator}.
 *
 * @param destination the place the trip is to
 * @param startDate the first travel day
 * @param endDate the last travel day
 * @param constraints optional constraints, or null
 * @param minimumHotelRating minimum hotel rating from 1 to 5, or null for the default (BR2.12)
 */
public record PlanCreateRequest(
    String destination,
    LocalDate startDate,
    LocalDate endDate,
    String constraints,
    Integer minimumHotelRating) {

  /** Converts to the trip fields shared with chat requests. */
  public TripRequest toTrip() {
    return new TripRequest(destination, startDate, endDate, constraints);
  }
}
