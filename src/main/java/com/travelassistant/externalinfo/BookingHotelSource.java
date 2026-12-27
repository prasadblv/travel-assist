package com.travelassistant.externalinfo;

import java.util.List;

/**
 * The Booking.com hotel source, as a stub (FR5.2, US5.2). Booking.com's public documentation does
 * not give a hotel-search endpoint that can be called with a plain key, and its rate limits and
 * cost are open (open item 3, OQ-2). Rather than invent an endpoint, this adapter is connected to
 * nothing: every search fails with {@link ExternalInfoErrorCode#NOT_CONNECTED}, which the plan
 * shows as unavailable. The key is held so the adapter can be completed later without a settings
 * change; it is never printed.
 */
final class BookingHotelSource implements HotelSource {

  /** The name shown to travellers and in the log. */
  static final String LABEL = "Booking.com";

  private final String apiKey;

  /**
   * Creates the stub.
   *
   * @param apiKey the Booking.com key, already checked for presence at startup
   */
  BookingHotelSource(String apiKey) {
    this.apiKey = apiKey;
  }

  /**
   * Refuses every search, because no endpoint is connected (open item 3).
   *
   * @param city the city (unused)
   * @return never returns normally
   * @throws ExternalInfoException always, with code NOT_CONNECTED
   */
  @Override
  public List<HotelOffer> search(String city) {
    throw new ExternalInfoException(
        ExternalInfoErrorCode.NOT_CONNECTED,
        LABEL + " is not connected in this release (open item 3).");
  }

  /**
   * Prints the stub without the key.
   *
   * @return a safe summary
   */
  @Override
  public String toString() {
    return "BookingHotelSource[apiKey=" + (apiKey == null ? "absent" : "<redacted>") + "]";
  }
}
