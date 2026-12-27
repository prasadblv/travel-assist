package com.travelassistant.planning;

/**
 * Chat response body (contract ChatReply). {@code plan} is present only when the request asked for
 * a plan and the plan was saved (AC2.4.1).
 *
 * @param conversationId the conversation the exchange was stored in
 * @param reply the assistant's reply; for a plan, the plan's summary
 * @param plan the saved plan, or null
 */
public record ChatReply(String conversationId, String reply, PlanDetails plan) {}
