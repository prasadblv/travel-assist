package com.travelassistant.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelassistant.identity.Caller;
import com.travelassistant.identity.Role;
import com.travelassistant.shared.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Minimal chat (BR6.2, BR6.3): ownership, empty messages, and the fixed reply. */
class ChatServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
  private static final UUID CONVERSATION = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

  private ConversationStore conversations;
  private ChatService chat;
  private Caller owner;

  @BeforeEach
  void setUp() {
    conversations = mock(ConversationStore.class);
    chat = new ChatService(conversations, Clock.fixed(NOW, ZoneOffset.UTC));
    owner = new Caller(OWNER, Role.TRAVELLER, "jti-owner", NOW.plus(Duration.ofMinutes(60)));
  }

  @Test
  void fixedReplyIsTheSkeletonMessage() {
    assertThat(ChatService.FIXED_REPLY).isEqualTo("Planning will arrive in a later release.");
  }

  @Test
  void startsANewConversationOwnedByTheCallerWhenNoIdIsGiven() {
    when(conversations.create(eq(OWNER), eq(NOW)))
        .thenReturn(new Conversation(CONVERSATION, OWNER, NOW));

    ChatReply reply = chat.exchange(owner, null, "Hello there");

    assertThat(reply.conversationId()).isEqualTo(CONVERSATION.toString());
    assertThat(reply.reply()).isEqualTo(ChatService.FIXED_REPLY);
    verify(conversations).appendMessage(CONVERSATION, MessageRole.USER, "Hello there", NOW);
    verify(conversations)
        .appendMessage(CONVERSATION, MessageRole.ASSISTANT, ChatService.FIXED_REPLY, NOW);
  }

  @Test
  void appendsToAnExistingConversationOfTheCaller() {
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OWNER, NOW)));

    ChatReply reply = chat.exchange(owner, CONVERSATION.toString(), "Second message");

    assertThat(reply.conversationId()).isEqualTo(CONVERSATION.toString());
    verify(conversations, never()).create(any(), any());
    verify(conversations).appendMessage(CONVERSATION, MessageRole.USER, "Second message", NOW);
  }

  @Test
  void refusesAnUnknownConversationWithNotFoundAndWritesNothing() {
    when(conversations.find(CONVERSATION)).thenReturn(Optional.empty());

    assertRefused(
        () -> chat.exchange(owner, CONVERSATION.toString(), "Hi"),
        "NOT_FOUND",
        HttpStatus.NOT_FOUND);
    verify(conversations, never()).appendMessage(any(), any(), any(), any());
  }

  @Test
  void refusesAnotherUsersConversationWithNotOwnerAndWritesNothing() {
    when(conversations.find(CONVERSATION))
        .thenReturn(Optional.of(new Conversation(CONVERSATION, OTHER, NOW)));

    assertRefused(
        () -> chat.exchange(owner, CONVERSATION.toString(), "Hi"),
        "NOT_OWNER",
        HttpStatus.FORBIDDEN);
    verify(conversations, never()).appendMessage(any(), any(), any(), any());
  }

  @Test
  void treatsAMalformedConversationIdAsUnknown() {
    assertRefused(
        () -> chat.exchange(owner, "not-a-conversation-id", "Hi"),
        "NOT_FOUND",
        HttpStatus.NOT_FOUND);
    verifyNoInteractions(conversations);
  }

  @Test
  void refusesAnEmptyMessageWithValidationFailure() {
    for (String empty : new String[] {null, "", "   "}) {
      assertThatThrownBy(() -> chat.exchange(owner, null, empty))
          .isInstanceOfSatisfying(
              ApiException.class,
              refusal -> {
                assertThat(refusal.getCode()).isEqualTo("VALIDATION_FAILED");
                assertThat(refusal.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(refusal.getField()).isEqualTo("message");
              });
    }
    verifyNoInteractions(conversations);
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
