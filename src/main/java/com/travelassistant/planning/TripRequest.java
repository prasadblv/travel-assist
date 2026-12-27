package com.travelassistant.planning;

import java.time.LocalDate;

/**
 * The trip a traveller asks for (FR2.1, AC2.1.1): a destination, the first and last travel day, and
 * optional constraints in the traveller's words. Destination and dates are structured fields
 * because free-text extraction needs a model, which is not configured by default.
 *
 * @param destination the place the trip is to; required for a plan (AC2.1.2)
 * @param startDate the first travel day
 * @param endDate the last travel day, not before the first
 * @param constraints optional constraints, such as budget or pace; may be null
 */
public record TripRequest(
    String destination, LocalDate startDate, LocalDate endDate, String constraints) {}
