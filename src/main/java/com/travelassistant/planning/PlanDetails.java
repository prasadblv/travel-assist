package com.travelassistant.planning;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * A plan with its contents (contract PlanDetails). {@code availability} and {@code reviews} are the
 * text "none found" until the source is confirmed (US3.4, AC3.4.1, open item 2). The additive
 * fields (minimumHotelRating, constraints, narrative, knowledge, knowledgeUnavailable, createdAt)
 * do not change an existing field.
 *
 * @param planId the plan
 * @param destination the place the trip is to
 * @param startDate the first travel day
 * @param endDate the last travel day
 * @param status one of the {@link PlanStatus} values
 * @param days each travel day with its number
 * @param weather the weather section
 * @param hotels the hotel section
 * @param attractions the attraction section
 * @param availability the availability value, or "none found"
 * @param reviews the reviews value, or "none found"
 * @param minimumHotelRating the hotel rating the plan was made with
 * @param constraints the constraints the traveller gave, or null
 * @param narrative the plan text
 * @param knowledge the knowledge matches used
 * @param knowledgeUnavailable true when the knowledge base did not answer
 * @param createdAt when the plan was saved
 */
public record PlanDetails(
    String planId,
    String destination,
    LocalDate startDate,
    LocalDate endDate,
    String status,
    List<PlanDay> days,
    Section weather,
    Section hotels,
    Section attractions,
    String availability,
    String reviews,
    int minimumHotelRating,
    String constraints,
    String narrative,
    List<KnowledgeMatch> knowledge,
    boolean knowledgeUnavailable,
    Instant createdAt) {

  /** The text shown when the source of a value is not confirmed (open item 2). */
  public static final String NONE_FOUND = "none found";

  /**
   * One travel day of a plan.
   *
   * @param day the day number, from 1
   * @param date the calendar date
   */
  public record PlanDay(int day, LocalDate date) {}

  /**
   * Builds the contract view of a stored plan.
   *
   * @param plan the stored plan
   * @return the details
   */
  public static PlanDetails of(StoredPlan plan) {
    PlanContent content = plan.content();
    return new PlanDetails(
        plan.planId().toString(),
        plan.destination(),
        plan.startDate(),
        plan.endDate(),
        plan.status(),
        daysBetween(plan.startDate(), plan.endDate()),
        content.weather(),
        content.hotels(),
        content.attractions(),
        NONE_FOUND,
        NONE_FOUND,
        plan.minimumHotelRating(),
        plan.constraints(),
        content.narrative(),
        content.knowledge(),
        content.knowledgeUnavailable(),
        plan.createdAt());
  }

  /**
   * Lists the travel days from the first day to the last, inclusive.
   *
   * @param start the first day
   * @param end the last day
   * @return the days, numbered from 1
   */
  static List<PlanDay> daysBetween(LocalDate start, LocalDate end) {
    long count = ChronoUnit.DAYS.between(start, end) + 1;
    List<PlanDay> days = new ArrayList<>();
    for (int index = 0; index < count; index++) {
      days.add(new PlanDay(index + 1, start.plusDays(index)));
    }
    return days;
  }
}
