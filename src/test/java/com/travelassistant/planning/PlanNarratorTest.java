package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.travelassistant.TestSecrets;
import com.travelassistant.chat.ChatMessage;
import com.travelassistant.chat.MessageRole;
import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.llm.LlmClient;
import com.travelassistant.llm.LlmClientFactory;
import com.travelassistant.llm.LlmErrorCode;
import com.travelassistant.llm.LlmException;
import com.travelassistant.llm.LlmMessage;
import com.travelassistant.llm.LlmProperties.ProviderSettings;
import com.travelassistant.llm.LlmRequest;
import com.travelassistant.llm.LlmRole;
import com.travelassistant.shared.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

/** Plan and chat narrative generation with and without a configured model (FR2.1, FR2.2, CR1.3). */
class PlanNarratorTest {

  private static final TripRequest TRIP =
      new TripRequest("Osaka", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 2), "ramen");
  private static final PlanningProperties PROPS =
      new PlanningProperties(
          Duration.ofSeconds(3), Duration.ofSeconds(3), Duration.ofSeconds(10), 4, 30, 6);

  private final LlmClientFactory factory = mock(LlmClientFactory.class);
  private final LlmClient client = mock(LlmClient.class);
  private final JsonMapper mapper = JsonMapper.builder().build();
  private final PlanNarrator narrator = new PlanNarrator(factory, PROPS, mapper);

  @Test
  void plainNarrativeIncludesSectionsAndKnowledgeWithoutAModel() {
    when(factory.client()).thenReturn(Optional.empty());
    GatheredInfo info =
        new GatheredInfo(
            Section.available(
                Map.of(
                    "days",
                    List.of(
                        Map.of(
                            "date",
                            "2027-05-01",
                            "minC",
                            15,
                            "maxC",
                            24,
                            "description",
                            "sunny")))),
            Section.available(
                Map.of("hotels", List.of(Map.of("name", "Osaka Inn", "rating", 4.5)))),
            Section.available(Map.of("attractions", List.of(Map.of("name", "Dotonbori")))),
            List.of(new KnowledgeMatch("d1", "Osaka food guide", "ramen", 0.9f)),
            false);

    String text = narrator.narrate(TRIP, 4, info);

    assertThat(text)
        .contains("Trip to Osaka")
        .contains("2 days")
        .contains("15 to 24 C")
        .contains("Osaka Inn (4.5 stars)")
        .contains("Dotonbori")
        .contains("Osaka food guide");
  }

  @Test
  void plainNarrativeHandlesUnavailableNoneAtRatingAndEmptySections() {
    when(factory.client()).thenReturn(Optional.empty());
    GatheredInfo unavailable =
        new GatheredInfo(
            Section.unavailable("Weather source off"),
            Section.noneAtRating(Map.of("hotels", List.of()), "No hotel at rating 5."),
            Section.unavailable("Places off"),
            List.of(),
            true);
    assertThat(PlanNarrator.plainNarrative(TRIP, unavailable))
        .contains("Unavailable right now. Weather source off")
        .contains("No hotel at rating 5.")
        .contains("did not answer");

    GatheredInfo empty =
        new GatheredInfo(
            Section.available(Map.of("note", "no forecast")),
            Section.available(Map.of()),
            Section.available(Map.of("note", "no places")),
            List.of(),
            false);
    assertThat(PlanNarrator.plainNarrative(TRIP, empty))
        .contains("no forecast")
        .contains("none found.")
        .contains("no places")
        .contains("No matching travel knowledge");
  }

  @Test
  void modelNarrativeAndReplyUseConfiguredClientAndHistory() {
    ProviderSettings settings =
        new ProviderSettings(
            "https://example.invalid",
            "test-model",
            TestSecrets.get("test.credentials.llm-api-key"),
            Duration.ofSeconds(30),
            500);
    when(factory.client()).thenReturn(Optional.of(client));
    when(factory.requireClient()).thenReturn(client);
    when(factory.settings()).thenReturn(Optional.of(settings));
    when(client.complete(any(LlmRequest.class))).thenReturn("Model plan text", "Model chat reply");

    GatheredInfo info =
        new GatheredInfo(
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.unavailable("off"),
            List.of(new KnowledgeMatch("d1", "Title", "excerpt", 0.5f)),
            false);
    assertThat(narrator.narrate(TRIP, 4, info)).isEqualTo("Model plan text");

    List<ChatMessage> history =
        List.of(
            new ChatMessage(MessageRole.USER, "Hi", Instant.now()),
            new ChatMessage(MessageRole.ASSISTANT, "Hello", Instant.now()));
    assertThat(narrator.reply(history, "Where should I go?")).isEqualTo("Model chat reply");

    ArgumentCaptor<LlmRequest> captured = ArgumentCaptor.forClass(LlmRequest.class);
    org.mockito.Mockito.verify(client, org.mockito.Mockito.times(2)).complete(captured.capture());
    List<LlmRequest> requests = captured.getAllValues();
    assertThat(requests.get(1).messages())
        .extracting(msg -> msg.role())
        .containsExactly(LlmRole.USER, LlmRole.ASSISTANT, LlmRole.USER);
    assertThat(requests.get(1).timeout()).isEqualTo(Duration.ofSeconds(10));
    assertThat(narrator.reply(List.of(), "Hi")).isEqualTo("Model chat reply");
  }

  @Test
  void modelPlanNarrationIncludesPriorConversationMessagesBeforeFacts() {
    ProviderSettings settings =
        new ProviderSettings(
            "https://example.invalid",
            "test-model",
            TestSecrets.get("test.credentials.llm-api-key"),
            Duration.ofSeconds(30),
            500);
    when(factory.client()).thenReturn(Optional.of(client));
    when(factory.requireClient()).thenReturn(client);
    when(factory.settings()).thenReturn(Optional.of(settings));
    when(client.complete(any(LlmRequest.class))).thenReturn("Plan with context");

    List<ChatMessage> history =
        List.of(
            new ChatMessage(MessageRole.USER, "I love museums", Instant.now()),
            new ChatMessage(MessageRole.ASSISTANT, "Which city?", Instant.now()));
    GatheredInfo info =
        new GatheredInfo(
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.unavailable("off"),
            List.of(),
            false);

    String narrative = narrator.narrate(TRIP, 4, info, history);
    assertThat(narrative).isEqualTo("Plan with context");

    ArgumentCaptor<LlmRequest> captor = ArgumentCaptor.forClass(LlmRequest.class);
    org.mockito.Mockito.verify(client).complete(captor.capture());
    List<LlmMessage> sent = captor.getValue().messages();
    assertThat(sent).hasSize(3);
    assertThat(sent.get(0).text()).isEqualTo("I love museums");
    assertThat(sent.get(1).text()).isEqualTo("Which city?");
    assertThat(sent.get(1).role()).isEqualTo(LlmRole.ASSISTANT);
    assertThat(sent.get(2).text()).contains("Osaka");
  }

  @Test
  void noModelChatReplyAsksForDestinationAndDates() {
    when(factory.client()).thenReturn(Optional.empty());
    assertThat(narrator.reply(List.of(), "Hello")).isEqualTo(PlanNarrator.NO_MODEL_REPLY);
  }

  @Test
  void modelFailuresMapToStableCodesWithoutLeaking() {
    when(factory.client()).thenReturn(Optional.of(client));
    when(factory.requireClient()).thenReturn(client);
    when(factory.settings())
        .thenReturn(
            Optional.of(
                new ProviderSettings(
                    "https://example.invalid",
                    "test-model",
                    TestSecrets.get("test.credentials.llm-api-key"),
                    Duration.ofSeconds(30),
                    500)));
    when(client.complete(any(LlmRequest.class)))
        .thenThrow(new LlmException(LlmErrorCode.LLM_TIMEOUT, "timeout"))
        .thenThrow(new LlmException(LlmErrorCode.LLM_UNAVAILABLE, "down"))
        .thenThrow(new LlmException(LlmErrorCode.LLM_REJECTED, "rejected"));

    GatheredInfo info =
        new GatheredInfo(
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.unavailable("off"),
            List.of(),
            false);
    for (String expected : new String[] {"LLM_TIMEOUT", "LLM_UNAVAILABLE", "LLM_REJECTED"}) {
      assertThatThrownBy(() -> narrator.narrate(TRIP, 4, info))
          .isInstanceOfSatisfying(
              ApiException.class,
              refusal -> {
                assertThat(refusal.getCode()).isEqualTo(expected);
                assertThat(refusal.getStatus())
                    .isIn(
                        HttpStatus.GATEWAY_TIMEOUT,
                        HttpStatus.SERVICE_UNAVAILABLE,
                        HttpStatus.BAD_GATEWAY);
              });
    }
  }
}
