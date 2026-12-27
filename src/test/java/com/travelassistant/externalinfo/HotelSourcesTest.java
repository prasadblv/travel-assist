package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import org.junit.jupiter.api.Test;

/**
 * The hotel sources that are not connected yet (open item 3): Booking.com is a stub that never
 * calls out, and the provider none reports itself as off. Both fail with NOT_CONNECTED, which the
 * plan shows as an unavailable section.
 */
class HotelSourcesTest {

  private static final String BOOKING_KEY = TestSecrets.get("test.credentials.booking-api-key");

  @Test
  void theBookingStubRefusesEverySearchAsNotConnected() {
    BookingHotelSource booking = new BookingHotelSource(BOOKING_KEY);

    assertThatThrownBy(() -> booking.search("Paris"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure -> {
              assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.NOT_CONNECTED);
              assertThat(failure.getMessage()).contains("open item 3");
            });
  }

  @Test
  void theBookingStubPrintsNoKey() {
    assertThat(new BookingHotelSource(BOOKING_KEY).toString())
        .contains("<redacted>")
        .doesNotContain(BOOKING_KEY);
  }

  @Test
  void theNoneProviderReportsHotelSearchAsNotSwitchedOn() {
    HotelSource off = ExternalInfoSources.hotels(null);

    assertThatThrownBy(() -> off.search("Paris"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure -> {
              assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.NOT_CONNECTED);
              assertThat(failure.getMessage())
                  .isEqualTo("Hotel search is not switched on for this environment.");
            });
  }
}
