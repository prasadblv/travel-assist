package com.travelassistant.planning;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration under {@code app.planning} (unit u3-planning). Every value the requirements leave
 * open is a stated default in application.yml; the bounds below are guards set by this unit, not
 * requirements (decisions D-U3-x in code-summary.md). Startup refuses an unusable value.
 *
 * @param onlineTimeout time allowed for each online source, the three calls run in parallel (NFR1)
 * @param knowledgeTimeout time allowed for the knowledge retrieval for a plan (NFR2, NFR6)
 * @param modelTimeout the longest time a plan waits for the chat model (NFR1 guard)
 * @param defaultMinimumHotelRating the hotel rating used when a request gives none (open item 1)
 * @param maxTripDays the longest trip a plan covers, in days (guard)
 * @param contextMessages how many earlier messages of a conversation are sent to the model (US2.3)
 */
@ConfigurationProperties(prefix = "app.planning")
public record PlanningProperties(
    Duration onlineTimeout,
    Duration knowledgeTimeout,
    Duration modelTimeout,
    int defaultMinimumHotelRating,
    int maxTripDays,
    int contextMessages) {

  /** Compact constructor: refuses values that would break a plan at runtime. */
  public PlanningProperties {
    requirePositive(onlineTimeout, "online-timeout");
    requirePositive(knowledgeTimeout, "knowledge-timeout");
    requirePositive(modelTimeout, "model-timeout");
    if (defaultMinimumHotelRating < 1 || defaultMinimumHotelRating > 5) {
      throw new IllegalStateException(
          "app.planning.default-minimum-hotel-rating must be from 1 to 5. "
              + "The application will not start.");
    }
    if (maxTripDays < 1) {
      throw new IllegalStateException("app.planning.max-trip-days must be positive.");
    }
    if (contextMessages < 0) {
      throw new IllegalStateException("app.planning.context-messages must not be negative.");
    }
  }

  private static void requirePositive(Duration value, String name) {
    if (value == null || value.isZero() || value.isNegative()) {
      throw new IllegalStateException(
          "app.planning." + name + " must be positive. The application will not start.");
    }
  }
}
