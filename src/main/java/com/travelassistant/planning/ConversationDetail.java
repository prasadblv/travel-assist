package com.travelassistant.planning;

import com.travelassistant.chat.MessageRole;
import java.time.Instant;
import java.util.List;

/**
 * One conversation with its messages, owner only (contract GET /conversations/{id}, FR2.3). The
 * contract names the operation but not its body; this shape is the additive one recorded in
 * code-summary.md.
 *
 * @param conversationId the conversation
 * @param createdAt when it started
 * @param messages the messages, oldest first
 */
public record ConversationDetail(String conversationId, Instant createdAt, List<Message> messages) {

  /**
   * One message of the conversation.
   *
   * @param role who wrote it
   * @param text the text as written
   * @param sentAt when it was written
   * @param planId the plan the message produced, or null
   */
  public record Message(MessageRole role, String text, Instant sentAt, String planId) {}
}
