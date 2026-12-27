package com.travelassistant.chat;

import com.travelassistant.planning.PlanDetails;

public record ChatReply(String conversationId, String reply, PlanDetails plan) {
  public ChatReply(String conversationId, String reply) {
    this(conversationId, reply, null);
  }
}
