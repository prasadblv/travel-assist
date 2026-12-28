package com.travelassistant.planning;

/**
 * Chat request body (contract ChatMessageRequest: {@code conversationId}, {@code message}, {@code
 * minimumHotelRating}; {@code trip} is an additive optional shortcut). Omit {@code conversationId}
 * to start a new conversation (Q5 A). A travel request is recognized either from {@code trip} or
 * from plain-language travel intent and destination in {@code message} (FR2.1, FR2.2).
 *
 * @param conversationId existing conversation, or null
 * @param message the traveller's message; required unless a trip is given
 * @param minimumHotelRating the lowest hotel rating to show, from 1 to 5; default 4 (open item 1)
 * @param trip the trip to plan, or null for a chat message
 */
public record ChatMessageRequest(
    String conversationId, String message, Integer minimumHotelRating, TripRequest trip) {}
