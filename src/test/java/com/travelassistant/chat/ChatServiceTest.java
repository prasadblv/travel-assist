package com.travelassistant.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.identity.Caller;
import com.travelassistant.identity.Role;
import com.travelassistant.planning.ChatMessageRequest;
import com.travelassistant.planning.PlanDetails;
import com.travelassistant.planning.PlanNarrator;
import com.travelassistant.planning.PlanService;
import com.travelassistant.planning.PlanningErrors;
import com.travelassistant.planning.PlanningProperties;
import com.travelassistant.planning.TripRequest;
import com.travelassistant.shared.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Chat orchestration of U3: plan generation, BR2.2 ask-once, chat replies, and ownership. */
class ChatServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
  private static final UUID CONVERSATION = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
  private static final UUID PLAN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");

  private final ConversationStore conversations = mock(ConversationStore.class);
  private final PlanService plans = mock(PlanService.class);
  private final PlanNarrator narrator = mock(PlanNarrator.class);
  private final PlanningProperties properties =
      new PlanningProperties(
          Duration.ofSeconds(3), Duration.ofSeconds(3), Duration.ofSeconds(10), 4, 30, 6);
  private ChatService chat;
  private Caller owner;

  @BeforeEach
  void setUp() {
    chat =
        new ChatService(
            conversations, plans, narrator, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    owner = new Caller(OWNER, Role.TRAVELLER, "jti-owner", NOW.plus(Duration.ofMinutes(60)));
    when(conversations.create(eq(OWNER), eq(NOW)))
        .thenReturn(new Conversation(CONVERSATION, OWNER, NOW));
    when(conversations.recentMessages(eq(OWNER), any(), any(Integer.class))).thenReturn(List.of());
  }

  @Test
  void plainChatStoresUserAndAssistantMessagesAndReturnsNarratorReply() {
    when(narrator.reply(List.of(), "Hello there")).thenReturn("Tell me where you want to go.");

    ChatReply reply = chat.exchange(owner, null, "Hello there");

    assertThat(reply.conversationId()).isEqualTo(CONVERSATION.toString());
    assertThat(reply.reply()).isEqualTo("Tell me where you want to go.");
    assertThat(reply.plan()).isNull();
    verify(conversations)
        .appendMessage(OWNER, CONVERSATION, MessageRole.USER, "Hello there", NOW, null);
    verify(conversations)
        .appendMessage(OWNER, CONVERSATION, MessageRole.ASSISTANT, reply.reply(), NOW, null);
  }

  @Test
  void plainChatUsesExistingConversationHistoryAsContext() {
    List<ChatMessage> history =
        List.of(new ChatMessage(MessageRole.USER, "Earlier", NOW.minusSeconds(60)));
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));
    when(conversations.recentMessages(OWNER, CONVERSATION, 6)).thenReturn(history);
    when(narrator.reply(history, "Second message")).thenReturn("Context answer");

    ChatReply reply = chat.exchange(owner, CONVERSATION.toString(), "Second message");

    assertThat(reply.reply()).isEqualTo("Context answer");
    verify(conversations, never()).create(any(), any());
  }

  @Test
  void tripRequestGeneratesAndSavesPlanAndLinksAssistantMessage() {
    LocalDate start = LocalDate.of(2027, 2, 10);
    TripRequest trip = new TripRequest("Kyoto", start, start.plusDays(2), "temples");
    PlanDetails details =
        new PlanDetails(
            PLAN_ID.toString(),
            "Kyoto",
            start,
            start.plusDays(2),
            "draft",
            List.of(),
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.unavailable("off"),
            "none found",
            "none found",
            4,
            "temples",
            "Narrative plan",
            List.of(),
            false,
            NOW);
    when(plans.createPlan(eq(owner), any(TripRequest.class), eq(4), any(String.class), anyList()))
        .thenReturn(details);

    ChatReply reply =
        chat.exchange(owner, new ChatMessageRequest(null, "Plan Kyoto temples", null, trip));

    assertThat(reply.plan()).isEqualTo(details);
    assertThat(reply.reply()).isEqualTo("Narrative plan");
    verify(conversations)
        .appendMessage(OWNER, CONVERSATION, MessageRole.ASSISTANT, "Narrative plan", NOW, PLAN_ID);
  }

  @Test
  void tripWithoutMessageUsesDefaultUserTextAndExplicitRating() {
    TripRequest trip =
        new TripRequest("Rome", LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 11), null);
    when(plans.createPlan(eq(owner), any(TripRequest.class), eq(5), any(String.class), anyList()))
        .thenReturn(planDetails("Plan Rome"));
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));

    ChatReply reply =
        chat.exchange(owner, new ChatMessageRequest(CONVERSATION.toString(), null, 5, trip));

    assertThat(reply.plan()).isNotNull();
    verify(plans)
        .createPlan(eq(owner), any(TripRequest.class), eq(5), any(String.class), anyList());
  }

  @Test
  void missingDestinationAsksOnceThenRefusesSecondTurnWithNoDestination() {
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));
    TripRequest noCity = new TripRequest("  ", null, null, null);
    ChatReply first =
        chat.exchange(owner, new ChatMessageRequest(null, "I want a holiday", null, noCity));

    assertThat(first.plan()).isNull();
    assertThat(first.reply()).isEqualTo(PlanningErrors.DESTINATION_PROMPT);
    verifyNoInteractions(plans);

    when(conversations.recentMessages(OWNER, CONVERSATION, 6))
        .thenReturn(
            List.of(
                new ChatMessage(MessageRole.USER, "I want a holiday", NOW.minusSeconds(1), null),
                new ChatMessage(
                    MessageRole.ASSISTANT, PlanningErrors.DESTINATION_PROMPT, NOW, null)));

    assertRefused(
        () ->
            chat.exchange(
                owner, new ChatMessageRequest(CONVERSATION.toString(), null, null, noCity)),
        "NO_DESTINATION",
        HttpStatus.BAD_REQUEST);
    verifyNoInteractions(plans);
  }

  @Test
  void refusesUnknownOtherOwnerAndMalformedConversationIds() {
    when(conversations.find(CONVERSATION)).thenReturn(Optional.empty());
    assertRefused(
        () -> chat.exchange(owner, CONVERSATION.toString(), "Hi"),
        "NOT_FOUND",
        HttpStatus.NOT_FOUND);

    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OTHER, NOW)));
    assertRefused(
        () -> chat.exchange(owner, CONVERSATION.toString(), "Hi"),
        "NOT_OWNER",
        HttpStatus.FORBIDDEN);

    assertRefused(
        () -> chat.exchange(owner, "not-a-uuid", "Hi"), "NOT_FOUND", HttpStatus.NOT_FOUND);
  }

  @Test
  void refusesBlankMessageNullRequestAndInvalidTripWithoutGenerating() {
    for (String empty : new String[] {null, "", "   "}) {
      assertRefused(
          () -> chat.exchange(owner, null, empty), "VALIDATION_FAILED", HttpStatus.BAD_REQUEST);
    }
    assertRefused(
        () -> chat.exchange(owner, null, (String) null),
        "VALIDATION_FAILED",
        HttpStatus.BAD_REQUEST);
    assertRefused(
        () ->
            chat.exchange(
                owner,
                new ChatMessageRequest(null, null, 9, new TripRequest("Rome", null, null, null))),
        "VALIDATION_FAILED",
        HttpStatus.BAD_REQUEST);
    verifyNoInteractions(plans);
  }

  @Test
  void contractShapedPlainTextTripWithoutTripFieldGeneratesAndReturnsPlanWithHistory() {
    List<ChatMessage> history =
        List.of(new ChatMessage(MessageRole.USER, "I enjoy quiet gardens", NOW.minusSeconds(30)));
    when(conversations.recentMessages(OWNER, CONVERSATION, 6)).thenReturn(history);
    when(plans.createPlan(eq(owner), any(TripRequest.class), eq(4), any(String.class), eq(history)))
        .thenReturn(planDetails("Plan for Kyoto with gardens"));
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));

    ChatReply reply =
        chat.exchange(
            owner,
            new ChatMessageRequest(
                CONVERSATION.toString(), "Plan a 3-day trip to Kyoto", null, null));

    assertThat(reply.plan()).isNotNull();
    assertThat(reply.reply()).isEqualTo("Plan for Kyoto with gardens");
    org.mockito.ArgumentCaptor<TripRequest> tripCaptor =
        org.mockito.ArgumentCaptor.forClass(TripRequest.class);
    verify(plans)
        .createPlan(eq(owner), tripCaptor.capture(), eq(4), any(String.class), eq(history));
    assertThat(tripCaptor.getValue().destination()).isEqualTo("Kyoto");
    assertThat(tripCaptor.getValue().endDate())
        .isEqualTo(tripCaptor.getValue().startDate().plusDays(2));
    verify(conversations)
        .appendMessage(
            eq(OWNER),
            eq(CONVERSATION),
            eq(MessageRole.ASSISTANT),
            any(String.class),
            eq(NOW),
            eq(PLAN_ID));
  }

  @Test
  void plainTextTravelMessageWithoutDestinationFollowsAskOnceThenNoDestination() {
    ChatReply first =
        chat.exchange(owner, new ChatMessageRequest(null, "I want to plan a holiday", null, null));
    assertThat(first.plan()).isNull();
    assertThat(first.reply()).isEqualTo(PlanningErrors.DESTINATION_PROMPT);

    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));
    when(conversations.recentMessages(OWNER, CONVERSATION, 6))
        .thenReturn(
            List.of(
                new ChatMessage(MessageRole.USER, "I want to plan a holiday", NOW, null),
                new ChatMessage(
                    MessageRole.ASSISTANT,
                    PlanningErrors.DESTINATION_PROMPT,
                    NOW.plusSeconds(1),
                    null)));

    assertRefused(
        () ->
            chat.exchange(
                owner,
                new ChatMessageRequest(
                    CONVERSATION.toString(), "Plan a vacation trip", null, null)),
        "NO_DESTINATION",
        HttpStatus.BAD_REQUEST);
    verifyNoInteractions(plans);
  }

  private PlanDetails planDetails(String narrative) {
    LocalDate day = LocalDate.of(2027, 2, 10);
    Section off = Section.unavailable("off");
    return new PlanDetails(
        PLAN_ID.toString(),
        "Rome",
        day,
        day,
        "draft",
        List.of(),
        off,
        off,
        off,
        "none found",
        "none found",
        5,
        null,
        narrative,
        List.of(),
        true,
        NOW);
  }

  private static void assertRefused(Runnable action, String code, HttpStatus status) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo(code);
              assertThat(refusal.getStatus()).isEqualTo(status);
            });
  }
}
