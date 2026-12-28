package com.travelassistant.planning;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic intent and trip extraction from a plain-language chat {@code message}, so contract
 * {@code ChatMessageRequest} bodies ({@code {conversationId, message}}) produce real plans without
 * a configured model (FR2.1, FR2.2 intent classification, US2.1).
 *
 * <p>Rules kept simple and explicit: a message is a travel request when it contains a travel
 * keyword (plan, trip, itinerary, holiday, vacation, travel, getaway) or a destination preposition
 * phrase ("to Kyoto", "in Rome", "visit Barcelona"). Destination comes from "to &lt;Place&gt;" or
 * "in &lt;Place&gt;" (1 to 3 capitalized words, month names excluded). Explicit ISO dates ({@code
 * YYYY-MM-DD}) are used when present; otherwise a duration ("3-day", "5 days", default 3) starts
 * from tomorrow ({@code today + 1}) relative to the injected clock date. Missing destination is
 * left null so {@code ChatService} runs the BR2.2 ask-once flow before {@link TripValidator} is
 * called.
 */
public final class TripMessageParser {

  /** Default trip length in days when the message gives neither dates nor a duration. */
  public static final int DEFAULT_DURATION_DAYS = 3;

  private static final Pattern TRAVEL_WORD =
      Pattern.compile(
          "\\b(plan|planning|trip|itinerary|holiday|vacation|travel|getaway)\\b",
          Pattern.CASE_INSENSITIVE);

  private static final Pattern DESTINATION =
      Pattern.compile("\\b(?:to|in)\\s+([\\p{Lu}][\\p{L}'’-]+(?:\\s+[\\p{Lu}][\\p{L}'’-]+){0,2})");

  private static final Pattern ISO_DATE = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");

  private static final Pattern DURATION =
      Pattern.compile("(\\d{1,2})\\s*-?\\s*days?\\b", Pattern.CASE_INSENSITIVE);

  private static final Set<String> MONTHS =
      Set.of(
          "January",
          "Jan",
          "February",
          "Feb",
          "March",
          "Mar",
          "April",
          "Apr",
          "May",
          "June",
          "Jun",
          "July",
          "Jul",
          "August",
          "Aug",
          "September",
          "Sept",
          "Sep",
          "October",
          "Oct",
          "November",
          "Nov",
          "December",
          "Dec");

  private TripMessageParser() {}

  /**
   * Returns true when the message asks for a trip or names a destination to visit.
   *
   * @param message the stripped chat message, or null
   * @return true for a travel/planning request, false for ordinary conversation
   */
  public static boolean isTravelIntent(String message) {
    if (message == null || message.isBlank()) {
      return false;
    }
    return TRAVEL_WORD.matcher(message).find() || destination(message) != null;
  }

  /**
   * Extracts the destination named after "to" or "in" (or after "visit"), or null when none is
   * named.
   *
   * @param message the message text
   * @return the extracted place name, or null
   */
  public static String destination(String message) {
    if (message == null || message.isBlank()) {
      return null;
    }
    Matcher matcher = DESTINATION.matcher(message);
    while (matcher.find()) {
      String candidate = matcher.group(1).strip();
      if (!MONTHS.contains(candidate) && candidate.length() <= TripValidator.MAX_DESTINATION) {
        return candidate;
      }
    }
    return null;
  }

  /**
   * Builds a {@link TripRequest} from plain message text. The returned trip is not yet validated;
   * callers run {@link TripValidator#trip} after the BR2.2 missing-destination check.
   *
   * @param message the traveller's message
   * @param today today's UTC date (from the service clock)
   * @return the extracted trip request (destination may be null)
   */
  public static TripRequest toTrip(String message, LocalDate today) {
    String destination = destination(message);
    List<LocalDate> dates = extractDates(message);
    LocalDate start;
    LocalDate end;
    if (dates.size() >= 2) {
      start = dates.get(0);
      end = dates.get(1);
    } else {
      int duration = durationDays(message);
      start = dates.isEmpty() ? today.plusDays(1) : dates.get(0);
      end = start.plusDays(duration - 1L);
    }
    return new TripRequest(destination, start, end, boundedConstraints(message));
  }

  private static List<LocalDate> extractDates(String message) {
    List<LocalDate> found = new ArrayList<>();
    Matcher matcher = ISO_DATE.matcher(message);
    while (matcher.find()) {
      try {
        found.add(LocalDate.parse(matcher.group(1)));
      } catch (DateTimeParseException invalidDate) {
        // Ignore malformed calendar dates such as 2027-02-30; TripValidator checks null/ranges.
      }
    }
    return found;
  }

  private static int durationDays(String message) {
    if (message == null) {
      return DEFAULT_DURATION_DAYS;
    }
    Matcher matcher = DURATION.matcher(message.toLowerCase(Locale.ROOT));
    if (!matcher.find()) {
      return DEFAULT_DURATION_DAYS;
    }
    return Math.max(1, Integer.parseInt(matcher.group(1)));
  }

  private static String boundedConstraints(String message) {
    if (message == null || message.isBlank()) {
      return null;
    }
    String stripped = message.strip();
    return stripped.length() > TripValidator.MAX_CONSTRAINTS
        ? stripped.substring(0, TripValidator.MAX_CONSTRAINTS)
        : stripped;
  }
}
