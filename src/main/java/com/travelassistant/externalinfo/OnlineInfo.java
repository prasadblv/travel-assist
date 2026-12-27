package com.travelassistant.externalinfo;

import java.time.LocalDate;

/**
 * The online-information contract (C8, owned by U5 External Information, consumed by U3 Planning).
 * Each method returns a {@link Section}. A failing source is reported inside its section with
 * {@code unavailable} set, and is never raised to the caller, so one failure does not stop a plan
 * (US5.4, FR5.4).
 */
public interface OnlineInfo {

  /**
   * Weather for the plan dates (US5.1, FR5.1).
   *
   * @param destination the place the trip is to, as the traveller named it
   * @param startDate the first travel day
   * @param endDate the last travel day, not before the first
   * @return the weather section: day summaries, or unavailable with a reason
   * @throws IllegalArgumentException when the destination is blank or the dates are reversed
   */
  Section weatherFor(String destination, LocalDate startDate, LocalDate endDate);

  /**
   * Hotels in a city at or above a minimum star rating (US5.2, FR5.2).
   *
   * @param city the city to search
   * @param minimumRating the minimum star rating, from 1 to 5 (default 4 is set by the caller)
   * @return the hotel section: the hotels that meet the rating, a none-at-rating message, or
   *     unavailable with a reason
   * @throws IllegalArgumentException when the city is blank or the rating is outside 1 to 5
   */
  Section hotelsFor(String city, int minimumRating);

  /**
   * Attractions near a destination (US5.3, FR5.3).
   *
   * @param destination the place the trip is to
   * @return the attraction section, or unavailable with a reason
   * @throws IllegalArgumentException when the destination is blank
   */
  Section attractionsNear(String destination);
}
