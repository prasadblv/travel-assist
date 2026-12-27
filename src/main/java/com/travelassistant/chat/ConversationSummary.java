package com.travelassistant.chat;

import java.time.Instant;
import java.util.UUID;

/**
 * One row of the conversation list (contract ConversationPage item).
 *
 * @param conversationId the conversation
 * @param firstMessage the traveller's first message in it, shown as its title
 * @param createdAt when it started
 */
public record ConversationSummary(UUID conversationId, String firstMessage, Instant createdAt) {}
