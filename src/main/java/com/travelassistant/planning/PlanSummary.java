package com.travelassistant.planning;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One row of a plan list (contract PlanSummary; {@code createdAt} is an additive field for the
 * Created column of Screen 5).
 *
 * @param planId the plan
 * @param destination the place the trip is to
 * @param startDate the first travel day
 * @param endDate the last travel day
 * @param status one of the {@link PlanStatus} values
 * @param createdAt when the plan was saved
 */
public record PlanSummary(
    String planId,
    String destination,
    LocalDate startDate,
    LocalDate endDate,
    String status,
    Instant createdAt) {}
