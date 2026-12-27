package com.travelassistant.planning;

/**
 * Chat request body (contract ChatMessageRequest, with the U3 additions). Omit {@code
 * conversationId} to start a new conversation (Q5 A). Give {@code trip} to ask for a plan; without
 * it the message is a chat message and no plan is made (FR2.2).
 *
 * @param conversationId existing conversation, or null
 * @param message the traveller's message; required unless a trip is given
 * @param minimumHotelRating the lowest hotel rating to show, from 1 to 5; default 4 (open item 1)
 * @param trip the trip to plan, or null for a chat message
 */
public record ChatMessageRequest(
    String conversationId, String message, Integer minimumHotelRating, TripRequest trip) {}
