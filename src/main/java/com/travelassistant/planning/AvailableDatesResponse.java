package com.travelassistant.planning;

import java.time.LocalDate;
import java.util.List;

/**
 * The dates of a plan's travel window that are listed as available (contract
 * AvailableDatesResponse, FR4.4, AC3.3.2). Every date in the window is listed.
 *
 * @param planId the plan
 * @param travelWindow the first and last day of the plan
 * @param availableDates the dates within the window, in order
 */
public record AvailableDatesResponse(
    String planId, TravelWindow travelWindow, List<LocalDate> availableDates) {

  /**
   * The travel window of a plan.
   *
   * @param startDate the first travel day
   * @param endDate the last travel day
   */
  public record TravelWindow(LocalDate startDate, LocalDate endDate) {}
}
