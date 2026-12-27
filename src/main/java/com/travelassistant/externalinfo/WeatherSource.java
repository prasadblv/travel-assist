package com.travelassistant.externalinfo;

import java.time.LocalDate;
import java.util.List;

/**
 * One weather provider, seen by the service without its wire format. An implementation throws
 * {@link ExternalInfoException} for every failure; it never returns a partial answer.
 */
@FunctionalInterface
interface WeatherSource {

  /**
   * Forecast for the days of a trip that the provider covers.
   *
   * @param destination the place name
   * @param startDate the first travel day
   * @param endDate the last travel day
   * @return one summary per covered day, in date order; empty when no covered day falls in the
   *     window
   * @throws ExternalInfoException with the stable code for the failure
   */
  List<WeatherDay> forecast(String destination, LocalDate startDate, LocalDate endDate);
}
