package com.travelassistant.planning;

/**
 * The status of one plan (contract PlanStatusResponse, AC3.3.1).
 *
 * @param planId the plan
 * @param status one of the {@link PlanStatus} values
 */
public record PlanStatusResponse(String planId, String status) {}
