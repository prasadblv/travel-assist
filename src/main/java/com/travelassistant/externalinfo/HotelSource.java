package com.travelassistant.externalinfo;

import java.util.List;

/**
 * One hotel provider, seen by the service without its wire format. Rating filtering is not the
 * source's job; the service applies the minimum rating (AC5.2.1, AC5.2.2).
 */
@FunctionalInterface
interface HotelSource {

  /**
   * Hotels in a city, with their star ratings where the provider gives one.
   *
   * @param city the city to search
   * @return the hotels found; empty when the provider has none
   * @throws ExternalInfoException with the stable code for the failure
   */
  List<HotelOffer> search(String city);
}
