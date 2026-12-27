package com.travelassistant.chat;

import com.travelassistant.shared.PagePosition;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage of conversations and their messages (tables {@code conversation} and {@code
 * conversation_message}, contract C12). Owned by U3 from Bolt B5. Every operation takes the owner
 * and runs under that owner's row-level security context (NFR15), and every query also filters on
 * the owner. Rows created before {@code notBefore} are treated as gone (AC7.1.1).
 */
public interface ConversationStore {

  /**
   * Returns the owner of a conversation, for the 403-or-404 decision. It reads the owner id only.
   *
   * @param conversationId the conversation
   * @param notBefore the oldest creation time still served
   * @return the owner, or empty when the conversation does not exist or is past retention
   */
  Optional<UUID> ownerOf(UUID conversationId, Instant notBefore);

  /**
   * Finds a conversation of one owner.
   *
   * @param owner the signed-in user
   * @param conversationId the conversation
   * @param notBefore the oldest creation time still served
   * @return the conversation, or empty when it is not this owner's or is past retention
   */
  Optional<Conversation> find(UUID conversationId, UUID owner, Instant notBefore);

  /**
   * Finds a conversation for the owner-checking store implementation.
   *
   * @param conversationId the conversation
   * @return the conversation, or empty when it does not exist
   */
  Optional<Conversation> find(UUID conversationId);

  /**
   * Starts a conversation owned by a user.
   *
   * @param owner the owner
   * @param createdAt when it starts
   * @return the new conversation
   */
  Conversation create(UUID owner, Instant createdAt);

  /**
   * Appends a message, keeping the order it was written in.
   *
   * @param owner the owner of the conversation
   * @param conversationId the conversation
   * @param role who wrote the message
   * @param text the message text
   * @param sentAt when it was written
   * @param planId the plan the message produced, or null
   */
  void appendMessage(
      UUID owner, UUID conversationId, MessageRole role, String text, Instant sentAt, UUID planId);

  /**
   * Appends a message to a conversation when the implementation can enforce ownership itself.
   *
   * @param conversationId the conversation
   * @param role who wrote the message
   * @param text the message text
   * @param sentAt when it was written
   */
  void appendMessage(UUID conversationId, MessageRole role, String text, Instant sentAt);

  /**
   * Returns every message of one owner's conversation, oldest first.
   *
   * @param owner the owner
   * @param conversationId the conversation
   * @return the messages; empty when the conversation is not this owner's
   */
  List<ChatMessage> messages(UUID owner, UUID conversationId);

  /**
   * Returns the latest messages of one owner's conversation, oldest first, as model context
   * (US2.3). Messages of other conversations are never included.
   *
   * @param owner the owner
   * @param conversationId the conversation
   * @param limit the most messages to return
   * @return up to {@code limit} messages, oldest first
   */
  List<ChatMessage> recentMessages(UUID owner, UUID conversationId, int limit);

  /**
   * Returns one page of an owner's conversations, newest first (FR2.3).
   *
   * @param owner the owner
   * @param notBefore the oldest creation time still served
   * @param after the position after the previous page, or null for the first page
   * @param limit the most rows to return
   * @return up to {@code limit} summaries, newest first
   */
  List<ConversationSummary> page(UUID owner, Instant notBefore, PagePosition after, int limit);

  /**
   * Deletes conversations created before the cutoff (retention, C9). Messages go with them.
   *
   * @param cutoff rows created before this instant are removed
   * @return the number of conversations removed
   */
  int purgeCreatedBefore(Instant cutoff);
}
