package com.travelassistant.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The request and message records refuse malformed input before any provider is called. */
class LlmRequestTest {

  private static final LlmMessage ONE = new LlmMessage(LlmRole.USER, "Plan a trip");

  @Test
  void aRequestKeepsItsMessagesAsAnImmutableCopy() {
    List<LlmMessage> source = new ArrayList<>(List.of(ONE));
    LlmRequest request = new LlmRequest("", source, "model", 64, Duration.ofSeconds(5));
    source.add(new LlmMessage(LlmRole.ASSISTANT, "later"));

    assertThat(request.messages()).hasSize(1);
    assertThatThrownBy(() -> request.messages().add(ONE))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void aRequestWithNoMessagesIsRefused() {
    assertThatThrownBy(() -> new LlmRequest("", List.of(), "model", 64, Duration.ofSeconds(5)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least one message");
  }

  @Test
  void aRequestNeedsAPositiveReplyLimitAndTimeout() {
    List<LlmMessage> messages = List.of(ONE);

    assertThatThrownBy(() -> new LlmRequest("", messages, "model", 0, Duration.ofSeconds(5)))
        .hasMessageContaining("maxTokens");
    assertThatThrownBy(() -> new LlmRequest("", messages, "model", 64, Duration.ZERO))
        .hasMessageContaining("timeout");
  }

  @Test
  void aMessageNeedsTextAndARole() {
    assertThatThrownBy(() -> new LlmMessage(LlmRole.USER, " "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new LlmMessage(null, "hi")).isInstanceOf(NullPointerException.class);
  }
}
