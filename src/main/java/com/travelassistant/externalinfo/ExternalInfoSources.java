package com.travelassistant.externalinfo;

import com.travelassistant.externalinfo.ExternalInfoProperties.Attractions;
import com.travelassistant.externalinfo.ExternalInfoProperties.Hotels;
import com.travelassistant.externalinfo.ExternalInfoProperties.Weather;
import tools.jackson.databind.json.JsonMapper;

/**
 * Picks one adapter per source from its settings (U5, ADR-003). A source that is not switched on is
 * replaced by a stub that fails with {@link ExternalInfoErrorCode#NOT_CONNECTED}, so the plan still
 * gets an unavailable section with a clear reason and no call leaves the process.
 */
final class ExternalInfoSources {

  private ExternalInfoSources() {}

  /**
   * Builds the weather source.
   *
   * @param settings the weather settings, possibly absent
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   * @return the OpenWeatherMap adapter when switched on; otherwise a not-connected stub
   */
  static WeatherSource weather(
      Weather settings, JsonMapper mapper, ExternalHttpTransport transport) {
    if (settings == null || !settings.enabled()) {
      return (destination, startDate, endDate) -> {
        throw notSwitchedOn(OnlineInfoService.WEATHER_LABEL);
      };
    }
    return new OpenWeatherAdapter(
        settings.baseUrl(), settings.apiKey(), settings.timeout(), mapper, transport);
  }

  /**
   * Builds the hotel source.
   *
   * @param settings the hotel settings, possibly absent
   * @return the Booking.com stub for provider booking; otherwise a not-connected stub
   */
  static HotelSource hotels(Hotels settings) {
    if (ExternalInfoSettings.HOTELS_BOOKING.equals(ExternalInfoSettings.hotelProvider(settings))) {
      return new BookingHotelSource(settings.apiKey());
    }
    return city -> {
      throw notSwitchedOn(OnlineInfoService.HOTEL_LABEL);
    };
  }

  /**
   * Builds the attraction source.
   *
   * @param settings the attraction settings, possibly absent
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   * @return the Google Places adapter when switched on; otherwise a not-connected stub
   */
  static AttractionSource attractions(
      Attractions settings, JsonMapper mapper, ExternalHttpTransport transport) {
    if (settings == null || !settings.enabled()) {
      return destination -> {
        throw notSwitchedOn(OnlineInfoService.ATTRACTION_LABEL);
      };
    }
    return new GooglePlacesAdapter(
        settings.baseUrl(),
        settings.apiKey(),
        settings.timeout(),
        settings.searchRadiusMetres(),
        settings.maxResults(),
        mapper,
        transport);
  }

  private static ExternalInfoException notSwitchedOn(String label) {
    return new ExternalInfoException(
        ExternalInfoErrorCode.NOT_CONNECTED, label + " is not switched on for this environment.");
  }
}
