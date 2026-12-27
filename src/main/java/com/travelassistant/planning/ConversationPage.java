package com.travelassistant.planning;

import java.time.Instant;
import java.util.List;

/**
 * One page of the caller's conversations, newest first (contract ConversationPage, FR2.3).
 *
 * @param items the conversations on this page
 * @param nextCursor the cursor of the next page, or null on the last page
 */
public record ConversationPage(List<Item> items, String nextCursor) {

  /**
   * One conversation in the list.
   *
   * @param conversationId the conversation
   * @param firstMessage the traveller's first message, shown as its title
   * @param createdAt when it started
   */
  public record Item(String conversationId, String firstMessage, Instant createdAt) {}
}
