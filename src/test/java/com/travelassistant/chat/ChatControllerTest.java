package com.travelassistant.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelassistant.identity.Caller;
import com.travelassistant.identity.CallerAuthentication;
import com.travelassistant.identity.Role;
import com.travelassistant.shared.GlobalExceptionHandler;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Chat endpoint (contract C1, {@code POST /api/v1/chat/messages}). */
class ChatControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");

  private ConversationStore conversations;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    conversations = mock(ConversationStore.class);
    when(conversations.create(any(), any()))
        .thenReturn(
            new Conversation(UUID.fromString("00000000-0000-0000-0000-0000000000c1"), OWNER, NOW));
    com.travelassistant.planning.PlanService plans =
        mock(com.travelassistant.planning.PlanService.class);
    com.travelassistant.planning.PlanNarrator narrator =
        mock(com.travelassistant.planning.PlanNarrator.class);
    when(narrator.reply(any(), any())).thenReturn("Where would you like to travel?");
    com.travelassistant.planning.PlanningProperties properties =
        new com.travelassistant.planning.PlanningProperties(
            Duration.ofSeconds(3), Duration.ofSeconds(3), Duration.ofSeconds(10), 4, 30, 6);
    ChatService chat =
        new ChatService(
            conversations, plans, narrator, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    mockMvc =
        MockMvcBuilders.standaloneSetup(new ChatController(chat))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    Caller caller = new Caller(OWNER, Role.TRAVELLER, "jti-chat", NOW.plus(Duration.ofMinutes(60)));
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void sendingAMessageReturnsTheReplyAndConversationId() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/chat/messages")
                .contentType("application/json")
                .content("{\"message\":\"Where should I go?\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reply").value("Where would you like to travel?"))
        .andExpect(jsonPath("$.conversationId").value("00000000-0000-0000-0000-0000000000c1"));
  }

  @Test
  void plainLanguageTripRequestWithoutTripFieldReturnsSavedPlan() throws Exception {
    com.travelassistant.planning.PlanService plans =
        mock(com.travelassistant.planning.PlanService.class);
    when(plans.createPlan(any(), any(), any(), any(), any()))
        .thenReturn(
            new com.travelassistant.planning.PlanDetails(
                "00000000-0000-0000-0000-0000000000f9",
                "Kyoto",
                java.time.LocalDate.of(2026, 12, 26),
                java.time.LocalDate.of(2026, 12, 28),
                "draft",
                java.util.List.of(),
                null,
                null,
                null,
                "none found",
                "none found",
                4,
                null,
                "Trip to Kyoto plan text",
                java.util.List.of(),
                true,
                NOW));
    ChatService tripChat =
        new ChatService(
            conversations,
            plans,
            mock(com.travelassistant.planning.PlanNarrator.class),
            new com.travelassistant.planning.PlanningProperties(
                Duration.ofSeconds(3), Duration.ofSeconds(3), Duration.ofSeconds(10), 4, 30, 6),
            Clock.fixed(NOW, ZoneOffset.UTC));
    MockMvc tripMvc =
        MockMvcBuilders.standaloneSetup(new ChatController(tripChat))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    tripMvc
        .perform(
            post("/api/v1/chat/messages")
                .contentType("application/json")
                .content("{\"message\":\"Plan a 3-day trip to Kyoto\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.plan").isMap())
        .andExpect(jsonPath("$.plan.destination").value("Kyoto"))
        .andExpect(jsonPath("$.reply").value("Trip to Kyoto plan text"));
  }

  @Test
  void anEmptyMessageIsRefusedWithValidationFailure() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/chat/messages")
                .contentType("application/json")
                .content("{\"message\":\"  \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.field").value("message"));
  }
}
