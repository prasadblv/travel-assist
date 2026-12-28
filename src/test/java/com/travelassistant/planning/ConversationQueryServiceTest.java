package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.travelassistant.chat.ChatMessage;
import com.travelassistant.chat.Conversation;
import com.travelassistant.chat.ConversationStore;
import com.travelassistant.chat.ConversationSummary;
import com.travelassistant.chat.MessageRole;
import com.travelassistant.identity.Caller;
import com.travelassistant.identity.Role;
import com.travelassistant.shared.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Conversation list and detail ownership and paging rules (FR2.3). */
class ConversationQueryServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
  private static final UUID CONV_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
  private static final UUID PLAN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c2");

  private final ConversationStore store = mock(ConversationStore.class);
  private final ConversationQueryService service =
      new ConversationQueryService(store, Clock.fixed(NOW, ZoneOffset.UTC));
  private final Caller caller = new Caller(OWNER, Role.TRAVELLER, "jti", NOW.plusSeconds(3600));

  @BeforeEach
  void stubOwner() {
    when(store.ownerOf(CONV_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OWNER));
  }

  @Test
  void returnsConversationWithMessagesForItsOwner() {
    when(store.find(CONV_ID, OWNER, NOW.minus(Duration.ofDays(30))))
        .thenReturn(Optional.of(new Conversation(CONV_ID, OWNER, NOW)));
    when(store.messages(OWNER, CONV_ID))
        .thenReturn(
            List.of(
                new ChatMessage(MessageRole.USER, "Plan Kyoto", NOW, null),
                new ChatMessage(
                    MessageRole.ASSISTANT, "Here is a plan", NOW.plusSeconds(1), PLAN_ID)));

    ConversationDetail detail = service.get(caller, CONV_ID.toString());

    assertThat(detail.conversationId()).isEqualTo(CONV_ID.toString());
    assertThat(detail.messages()).hasSize(2);
    assertThat(detail.messages().get(0).planId()).isNull();
    assertThat(detail.messages().get(1).planId()).isEqualTo(PLAN_ID.toString());
  }

  @Test
  void enforces404And403OnConversationReads() {
    assertCode(() -> service.get(caller, "bad-id"), HttpStatus.NOT_FOUND);
    assertCode(() -> service.get(caller, null), HttpStatus.NOT_FOUND);

    when(store.ownerOf(CONV_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.empty());
    assertCode(() -> service.get(caller, CONV_ID.toString()), HttpStatus.NOT_FOUND);

    when(store.ownerOf(CONV_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OTHER));
    assertCode(() -> service.get(caller, CONV_ID.toString()), HttpStatus.FORBIDDEN);

    when(store.ownerOf(CONV_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OWNER));
    when(store.find(CONV_ID, OWNER, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.empty());
    assertCode(() -> service.get(caller, CONV_ID.toString()), HttpStatus.NOT_FOUND);
  }

  @Test
  void listsConversationsWithCursorPaging() {
    ConversationSummary one = new ConversationSummary(CONV_ID, "First", NOW);
    UUID id2 = UUID.fromString("00000000-0000-0000-0000-0000000000c9");
    ConversationSummary two = new ConversationSummary(id2, "Second", NOW.minusSeconds(5));
    when(store.page(eq(OWNER), any(), org.mockito.ArgumentMatchers.isNull(), eq(2)))
        .thenReturn(List.of(one, two));
    when(store.page(eq(OWNER), any(), any(com.travelassistant.shared.PagePosition.class), eq(2)))
        .thenReturn(List.of(two));

    ConversationPage first = service.list(caller, 1, null);
    assertThat(first.items()).hasSize(1);
    assertThat(first.nextCursor()).isNotNull();

    ConversationPage next = service.list(caller, 1, first.nextCursor());
    assertThat(next.items().get(0).firstMessage()).isEqualTo("Second");
    assertThat(next.nextCursor()).isNull();

    assertThatThrownBy(() -> service.list(caller, 500, null)).isInstanceOf(ApiException.class);
  }

  private static void assertCode(Runnable action, HttpStatus status) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class, refusal -> assertThat(refusal.getStatus()).isEqualTo(status));
  }
}
