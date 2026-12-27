package com.travelassistant.chat;

import java.time.Instant;
import java.util.UUID;

/**
 * One chat conversation of a user (entities.md, Conversation; Q5 A).
 *
 * @param conversationId stable identifier
 * @param ownerUserId the user who started it; only this user may read or append to it
 * @param createdAt when it was started
 */
public record Conversation(UUID conversationId, UUID ownerUserId, Instant createdAt) {}
