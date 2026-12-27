package com.travelassistant.chat;

import java.time.Instant;
import java.util.UUID;

public record ChatMessage(MessageRole role, String text, Instant sentAt, UUID planId) {

  public ChatMessage(MessageRole role, String text, Instant sentAt) {
    this(role, text, sentAt, null);
  }

  @Override
  public String toString() {
    return String.format(
        "ChatMessage{role=%s, text=%s, sentAt=%s, planId=%s}", role, text, sentAt, planId);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    ChatMessage that = (ChatMessage) o;
    return java.util.Objects.equals(planId, that.planId)
        && java.util.Objects.equals(text, that.text)
        && java.util.Objects.equals(sentAt, that.sentAt)
        && role == that.role;
  }

  @Override
  public int hashCode() {
    return java.util.Objects.hash(planId, text, sentAt, role);
  }
}
