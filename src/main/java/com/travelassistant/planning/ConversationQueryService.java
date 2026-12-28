package com.travelassistant.planning;

import com.travelassistant.chat.ChatMessage;
import com.travelassistant.chat.Conversation;
import com.travelassistant.chat.ConversationStore;
import com.travelassistant.chat.ConversationSummary;
import com.travelassistant.identity.Caller;
import com.travelassistant.shared.PageCursor;
import com.travelassistant.shared.PagePosition;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner-only conversation history reads for U3 (FR2.3, Screen 5): paged conversation list and one
 * conversation with its messages. Another owner's conversation gives 403 NOT_OWNER; an unknown,
 * malformed, or retention-expired id gives 404 NOT_FOUND.
 */
@Service
public class ConversationQueryService {

  private final ConversationStore conversations;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param conversations conversation storage
   * @param clock source of time
   */
  public ConversationQueryService(ConversationStore conversations, Clock clock) {
    this.conversations = conversations;
    this.clock = clock;
  }

  /** Returns the caller's conversations, newest first (FR2.3, contract ConversationPage). */
  @Transactional
  public ConversationPage list(Caller caller, Integer limit, String cursor) {
    int size = PageCursor.pageSize(limit);
    PagePosition after = cursor == null || cursor.isBlank() ? null : PageCursor.decode(cursor);
    Instant notBefore = clock.instant().minus(Duration.ofDays(30));
    List<ConversationSummary> found =
        conversations.page(caller.userId(), notBefore, after, size + 1);
    boolean hasMore = found.size() > size;
    List<ConversationSummary> shown = hasMore ? found.subList(0, size) : found;
    List<ConversationPage.Item> items =
        shown.stream()
            .map(
                row ->
                    new ConversationPage.Item(
                        row.conversationId().toString(), row.firstMessage(), row.createdAt()))
            .toList();
    String nextCursor =
        hasMore
            ? PageCursor.encode(
                new PagePosition(
                    shown.get(shown.size() - 1).createdAt(),
                    shown.get(shown.size() - 1).conversationId()))
            : null;
    return new ConversationPage(items, nextCursor);
  }

  /** Returns one conversation and its messages to its owner only (FR2.3). */
  @Transactional
  public ConversationDetail get(Caller caller, String conversationId) {
    UUID id = parseId(conversationId);
    Instant notBefore = clock.instant().minus(Duration.ofDays(30));
    UUID owner =
        conversations
            .ownerOf(id, notBefore)
            .orElseThrow(() -> PlanningErrors.notFound("The conversation was not found."));
    if (!owner.equals(caller.userId())) {
      throw PlanningErrors.notOwner();
    }
    Conversation conversation =
        conversations
            .find(id, caller.userId(), notBefore)
            .orElseThrow(() -> PlanningErrors.notFound("The conversation was not found."));
    List<ConversationDetail.Message> messages =
        conversations.messages(caller.userId(), id).stream().map(this::toDetailMessage).toList();
    return new ConversationDetail(
        conversation.conversationId().toString(), conversation.createdAt(), messages);
  }

  private ConversationDetail.Message toDetailMessage(ChatMessage message) {
    return new ConversationDetail.Message(
        message.role(),
        message.text(),
        message.sentAt(),
        message.planId() == null ? null : message.planId().toString());
  }

  private static UUID parseId(String conversationId) {
    try {
      return UUID.fromString(conversationId == null ? "" : conversationId.strip());
    } catch (IllegalArgumentException malformed) {
      throw PlanningErrors.notFound("The conversation was not found.");
    }
  }
}
