package com.travelassistant.externalinfo;

import java.util.List;

/** One attraction provider, seen by the service without its wire format. */
@FunctionalInterface
interface AttractionSource {

  /**
   * Attractions near a destination.
   *
   * @param destination the place name
   * @return the attractions, possibly empty
   * @throws ExternalInfoException with the stable code for the failure
   */
  List<Attraction> nearby(String destination);
}
