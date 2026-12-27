package com.travelassistant.externalinfo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One tool result in a plan (contract {@code Section}, FR5.4, US5.4). It is either data, or
 * unavailable with a reason. Hotels can also say that none met the minimum rating (AC5.2.2).
 *
 * @param data the result values; empty when unavailable
 * @param unavailable true when the source failed or is not switched on
 * @param reason the user-safe reason when unavailable; never a key or a provider payload
 * @param noneAtRating the message when no hotel met the minimum rating; otherwise null
 */
public record Section(
    Map<String, Object> data, boolean unavailable, String reason, String noneAtRating) {

  /**
   * Builds a section with data.
   *
   * @param data the values; copied
   * @return the section
   */
  public static Section available(Map<String, Object> data) {
    return new Section(Collections.unmodifiableMap(new LinkedHashMap<>(data)), false, null, null);
  }

  /**
   * Builds an unavailable section.
   *
   * @param reason the user-safe reason
   * @return the section
   */
  public static Section unavailable(String reason) {
    return new Section(Map.of(), true, reason, null);
  }

  /**
   * Builds a hotel section where no hotel met the minimum rating (AC5.2.2).
   *
   * @param data the values, including the empty hotel list; copied
   * @param message the message shown to the traveller
   * @return the section
   */
  public static Section noneAtRating(Map<String, Object> data, String message) {
    return new Section(
        Collections.unmodifiableMap(new LinkedHashMap<>(data)), false, null, message);
  }
}
