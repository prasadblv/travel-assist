package com.travelassistant.planning;

import java.time.LocalDate;

/**
 * Partial update of a caller-owned plan (PUT /api/v1/travel/plans/{id}). A null field keeps its
 * current value; omitted constraints clear only when sent explicitly as an empty string.
 *
 * @param status target status (draft, planned, or cancelled), or null
 * @param destination new destination, or null
 * @param startDate new first travel day, or null
 * @param endDate new last travel day, or null
 * @param constraints new constraints, or null to keep
 * @param minimumHotelRating new minimum hotel rating from 1 to 5, or null
 */
public record PlanUpdateRequest(
    String status,
    String destination,
    LocalDate startDate,
    LocalDate endDate,
    String constraints,
    Integer minimumHotelRating) {}
