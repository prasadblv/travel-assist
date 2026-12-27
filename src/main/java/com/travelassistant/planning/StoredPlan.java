package com.travelassistant.planning;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A saved plan as stored (table {@code plan}, contract C3 Plan entity).
 *
 * @param planId stable identifier
 * @param ownerUserId the user who asked for it; only this user may read it (NFR15)
 * @param destination the place the trip is to
 * @param startDate the first travel day
 * @param endDate the last travel day
 * @param constraints the constraints the traveller gave, or null
 * @param minimumHotelRating the hotel rating the plan was made with (AC5.2.1)
 * @param status one of the {@link PlanStatus} values
 * @param createdAt when it was saved; retention counts from here (AC7.1.1)
 * @param content the sections and the narrative
 */
public record StoredPlan(
    UUID planId,
    UUID ownerUserId,
    String destination,
    LocalDate startDate,
    LocalDate endDate,
    String constraints,
    int minimumHotelRating,
    String status,
    Instant createdAt,
    PlanContent content) {}
