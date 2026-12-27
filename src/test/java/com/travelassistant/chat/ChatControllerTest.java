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

/** Chat endpoint (contract C1, {@code POST /chat/messages}). */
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
    ChatService chat = new ChatService(conversations, Clock.fixed(NOW, ZoneOffset.UTC));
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
  void sendingAMessageReturnsTheFixedReplyAndConversationId() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/chat/messages")
                .contentType("application/json")
                .content("{\"message\":\"Where should I go?\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reply").value(ChatService.FIXED_REPLY))
        .andExpect(jsonPath("$.conversationId").value("00000000-0000-0000-0000-0000000000c1"));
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
