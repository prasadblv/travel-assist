package com.travelassistant.chat;

import com.travelassistant.identity.Caller;
import com.travelassistant.shared.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The minimal chat of the walking skeleton (BR6.2, BR6.3). Each exchange is stored in the caller's
 * own conversation and answered with the fixed reply. The whole exchange is one transaction, so a
 * database failure writes nothing (BR1.13).
 */
@Service
public class ChatService {

  /** The fixed reply until planning arrives in U3 (BR6.2). */
  public static final String FIXED_REPLY = "Planning will arrive in a later release.";

  private final ConversationStore conversations;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param conversations conversation storage
   * @param clock source of time
   */
  public ChatService(ConversationStore conversations, Clock clock) {
    this.conversations = conversations;
    this.clock = clock;
  }

  @Transactional
  public ChatReply exchange(Caller caller, String conversationId, String message) {
    if (message == null || message.isBlank()) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The message must not be empty.", "message");
    }
    Instant now = clock.instant();
    UUID target = resolveConversation(caller, conversationId, now);
    conversations.appendMessage(target, MessageRole.USER, message, now);
    conversations.appendMessage(target, MessageRole.ASSISTANT, FIXED_REPLY, now);
    return new ChatReply(target.toString(), FIXED_REPLY);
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
      return UUID.fromString(conversationId);
    } catch (IllegalArgumentException malformed) {
      throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "The conversation was not found.");
    }
  }
}
