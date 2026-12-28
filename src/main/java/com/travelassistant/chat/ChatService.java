package com.travelassistant.chat;

import com.travelassistant.identity.Caller;
import com.travelassistant.planning.ChatMessageRequest;
import com.travelassistant.planning.PlanDetails;
import com.travelassistant.planning.PlanNarrator;
import com.travelassistant.planning.PlanService;
import com.travelassistant.planning.PlanningErrors;
import com.travelassistant.planning.PlanningProperties;
import com.travelassistant.planning.TripMessageParser;
import com.travelassistant.planning.TripRequest;
import com.travelassistant.planning.TripValidator;
import com.travelassistant.shared.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chat exchange service of U3 (FR2.1, FR2.2, FR2.3, BR2.1 to BR2.4, BR2.12). A travel request —
 * either an additive {@code trip} object or plain-language {@code message} text (contract {@code
 * ChatMessageRequest} shape) — is classified by intent, checked for destination (BR2.2 ask-once),
 * enriched with this conversation's prior messages as context (BR2.3), and generates, narrates, and
 * saves a real plan under the caller's account. Non-travel chat is answered with history via {@link
 * PlanNarrator#reply}. The whole exchange is one transaction, so a model or database failure writes
 * nothing.
 */
@Service
public class ChatService {

  private final ConversationStore conversations;
  private final PlanService plans;
  private final PlanNarrator narrator;
  private final PlanningProperties properties;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param conversations conversation storage
   * @param plans plan generation and persistence
   * @param narrator plain chat reply writer
   * @param properties planning settings
   * @param clock source of time
   */
  public ChatService(
      ConversationStore conversations,
      PlanService plans,
      PlanNarrator narrator,
      PlanningProperties properties,
      Clock clock) {
    this.conversations = conversations;
    this.plans = plans;
    this.narrator = narrator;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Handles one chat request (BR2.1 token check already done by the security chain).
   *
   * @param caller the signed-in caller
   * @param request the chat or plan request
   * @return the assistant reply, with the saved plan when one was made
   */
  @Transactional
  public ChatReply exchange(Caller caller, ChatMessageRequest request) {
    if (request == null) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The request body is required.", null);
    }
    if (request.trip() != null) {
      return travelRequest(caller, request, request.trip());
    }
    String message = TripValidator.message(request.message(), true);
    if (TripMessageParser.isTravelIntent(message)) {
      TripRequest extracted = TripMessageParser.toTrip(message, LocalDate.now(clock));
      return travelRequest(caller, request, extracted);
    }
    return plainChat(caller, request, message);
  }

  /**
   * Compatibility overload for a plain chat message without a trip or rating.
   *
   * @param caller the signed-in caller
   * @param conversationId existing conversation id, or null
   * @param message the traveller's message
   * @return the reply
   */
  @Transactional
  public ChatReply exchange(Caller caller, String conversationId, String message) {
    return exchange(caller, new ChatMessageRequest(conversationId, message, null, null));
  }

  private ChatReply plainChat(Caller caller, ChatMessageRequest request, String message) {
    Instant now = clock.instant();
    UUID target = resolveConversation(caller, request.conversationId(), now);
    List<ChatMessage> history =
        conversations.recentMessages(caller.userId(), target, properties.contextMessages());
    String answer = narrator.reply(history, message);
    conversations.appendMessage(caller.userId(), target, MessageRole.USER, message, now, null);
    conversations.appendMessage(caller.userId(), target, MessageRole.ASSISTANT, answer, now, null);
    return new ChatReply(target.toString(), answer, null);
  }

  private ChatReply travelRequest(Caller caller, ChatMessageRequest request, TripRequest trip) {
    String message = TripValidator.message(request.message(), false);
    if (trip.destination() == null || trip.destination().isBlank()) {
      return askForDestination(caller, request, message);
    }
    TripRequest checked = TripValidator.trip(trip, properties.maxTripDays());
    int rating =
        TripValidator.rating(request.minimumHotelRating(), properties.defaultMinimumHotelRating());
    String userText =
        message != null
            ? message
            : "Plan a trip to "
                + checked.destination()
                + " from "
                + checked.startDate()
                + " to "
                + checked.endDate();
    Instant now = clock.instant();
    UUID target = resolveConversation(caller, request.conversationId(), now);
    List<ChatMessage> history =
        conversations.recentMessages(caller.userId(), target, properties.contextMessages());
    PlanDetails plan =
        plans.createPlan(caller, checked, rating, requestText(userText, trip), history);
    UUID planId = UUID.fromString(plan.planId());
    conversations.appendMessage(caller.userId(), target, MessageRole.USER, userText, now, null);
    conversations.appendMessage(
        caller.userId(), target, MessageRole.ASSISTANT, plan.narrative(), now, planId);
    return new ChatReply(target.toString(), plan.narrative(), plan);
  }

  /**
   * BR2.2 ask-once flow: the first travel request without a destination gets a question and saves
   * no plan. If the follow-up in the same conversation (answering our question) still has no
   * destination, refuse with 400 NO_DESTINATION.
   */
  private ChatReply askForDestination(Caller caller, ChatMessageRequest request, String message) {
    Instant now = clock.instant();
    UUID target = resolveConversation(caller, request.conversationId(), now);
    List<ChatMessage> history =
        conversations.recentMessages(caller.userId(), target, properties.contextMessages());
    if (!history.isEmpty()) {
      ChatMessage last = history.get(history.size() - 1);
      if (last.role() == MessageRole.ASSISTANT
          && PlanningErrors.DESTINATION_PROMPT.equals(last.text())) {
        throw PlanningErrors.noDestination();
      }
    }
    String userText = message != null ? message : "I would like to plan a trip.";
    conversations.appendMessage(caller.userId(), target, MessageRole.USER, userText, now, null);
    conversations.appendMessage(
        caller.userId(),
        target,
        MessageRole.ASSISTANT,
        PlanningErrors.DESTINATION_PROMPT,
        now,
        null);
    return new ChatReply(target.toString(), PlanningErrors.DESTINATION_PROMPT, null);
  }

  private static String requestText(String userText, TripRequest trip) {
    if (trip.constraints() != null && !trip.constraints().isBlank()) {
      return userText + " " + trip.constraints();
    }
    return userText;
  }

  private UUID resolveConversation(Caller caller, String conversationId, Instant now) {
    if (conversationId == null || conversationId.isBlank()) {
      return conversations.create(caller.userId(), now).conversationId();
    }
    UUID requested = parseId(conversationId);
    Conversation conversation =
        conversations
            .find(requested)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "NOT_FOUND", "The conversation was not found."));
    if (!conversation.ownerUserId().equals(caller.userId())) {
      throw new ApiException(
          HttpStatus.FORBIDDEN, "NOT_OWNER", "This conversation belongs to another user.");
    }
    return requested;
  }

  private static UUID parseId(String conversationId) {
    try {
      return UUID.fromString(conversationId.strip());
    } catch (IllegalArgumentException malformed) {
      throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "The conversation was not found.");
    }
  }
}
