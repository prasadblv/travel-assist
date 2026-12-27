package com.travelassistant.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Provider selection and startup refusals for the embedding layer (change request 2, Part A). */
class EmbeddingClientFactoryTest {

  private static final String KEY = TestSecrets.get("test.credentials.embedding-api-key");
  private static final JsonMapper MAPPER = JsonMapper.builder().build();
  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  @Test
  void theDefaultOpenAiSettingBuildsTheRequiredModelAt1536() {
    EmbeddingClientFactory factory =
        new EmbeddingClientFactory(properties("openai", openai(KEY, 1536, "", 100), null), MAPPER);

    assertThat(factory.provider()).isEqualTo(EmbeddingProvider.OPENAI);
    assertThat(factory.client()).isInstanceOf(OpenAiEmbeddingClient.class);
    assertThat(factory.client().model()).isEqualTo("text-embedding-3-small");
    assertThat(factory.client().dimensions()).isEqualTo(1536);
  }

  @Test
  void theVoyageSettingBuildsVoyage4At1024() {
    EmbeddingClientFactory factory =
        new EmbeddingClientFactory(properties("voyage", null, voyage(KEY, 1024, "", 100)), MAPPER);

    assertThat(factory.provider()).isEqualTo(EmbeddingProvider.VOYAGE);
    assertThat(factory.client()).isInstanceOf(VoyageEmbeddingClient.class);
    assertThat(factory.client().model()).isEqualTo("voyage-4");
    assertThat(factory.client().dimensions()).isEqualTo(1024);
  }

  @Test
  void aBlankModelFallsBackToTheProviderDefault() {
    EmbeddingClientFactory factory =
        new EmbeddingClientFactory(properties("voyage", null, voyage(KEY, 1024, " ", 100)), MAPPER);

    assertThat(factory.settings().model()).isEqualTo("voyage-4");
  }

  @Test
  void anUnknownProviderFailsAtStartupNamingTheAllowedValues() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("kimi", openai(KEY, 1536, "", 100), null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("openai or voyage")
        .hasMessageContaining("kimi");
  }

  @Test
  void aMissingOpenAiKeyFailsAtStartupNamingTheVariableNotTheValue() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai("", 1536, "", 100), null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("OPENAI_API_KEY")
        .hasMessageNotContaining(KEY);
  }

  @Test
  void aMissingVoyageKeyFailsAtStartupNamingItsVariable() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("voyage", null, voyage(" ", 1024, "", 100)), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VOYAGE_API_KEY");
  }

  @Test
  void aDimensionTheModelDoesNotServeFailsAtStartupAsDimensionMismatch() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai(KEY, 3072, "", 100), null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("EMBEDDING_DIMENSION_MISMATCH")
        .hasMessageContaining("[1536]");
  }

  @Test
  void aModelTheProviderDoesNotServeFailsAtStartup() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai(KEY, 1536, "text-embedding-ada-002", 100), null),
                    MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("text-embedding-ada-002");
  }

  @Test
  void aBatchSizeOutsideOneToAThousandFailsAtStartup() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai(KEY, 1536, "", 0), null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("batch-size");
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai(KEY, 1536, "", 1001), null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("batch-size");
  }

  @Test
  void aRelativeBaseUrlFailsAtStartup() {
    ProviderSettings relative =
        new ProviderSettings("api.openai.com/v1", "", 1536, KEY, TIMEOUT, 100);

    assertThatThrownBy(
            () -> new EmbeddingClientFactory(properties("openai", relative, null), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("base-url");
  }

  @Test
  void theSettingsPrintWithTheKeyRedacted() {
    String printed = openai(KEY, 1536, "", 100).toString();

    assertThat(printed).contains("<redacted>").doesNotContain(KEY);
  }

  @Test
  void voyageStartsWithoutAnOpenAiKeyBecauseOnlyTheChosenProviderIsRequired() {
    EmbeddingClientFactory factory =
        new EmbeddingClientFactory(
            properties("voyage", openai("", 1536, "", 100), voyage(KEY, 1024, "", 100)), MAPPER);

    assertThat(factory.provider()).isEqualTo(EmbeddingProvider.VOYAGE);
    assertThat(factory.client()).isInstanceOf(VoyageEmbeddingClient.class);
  }

  @Test
  void openAiStartsWithoutAVoyageKeyBecauseOnlyTheChosenProviderIsRequired() {
    EmbeddingClientFactory factory =
        new EmbeddingClientFactory(
            properties("openai", openai(KEY, 1536, "", 100), voyage("", 1024, "", 100)), MAPPER);

    assertThat(factory.provider()).isEqualTo(EmbeddingProvider.OPENAI);
    assertThat(factory.client()).isInstanceOf(OpenAiEmbeddingClient.class);
  }

  @Test
  void voyageWithNoVoyageKeyFailsEvenWhenAnOpenAiKeyIsPresent() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("voyage", openai(KEY, 1536, "", 100), voyage("", 1024, "", 100)),
                    MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VOYAGE_API_KEY")
        .hasMessageNotContaining(KEY);
  }

  @Test
  void openAiWithNoOpenAiKeyFailsEvenWhenAVoyageKeyIsPresent() {
    assertThatThrownBy(
            () ->
                new EmbeddingClientFactory(
                    properties("openai", openai("", 1536, "", 100), voyage(KEY, 1024, "", 100)),
                    MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("OPENAI_API_KEY");
  }

  private static EmbeddingProperties properties(
      String provider, ProviderSettings openai, ProviderSettings voyage) {
    return new EmbeddingProperties(provider, openai, voyage);
  }

  private static ProviderSettings openai(String key, int dims, String model, int batch) {
    return new ProviderSettings("https://api.openai.com/v1", model, dims, key, TIMEOUT, batch);
  }

  private static ProviderSettings voyage(String key, int dims, String model, int batch) {
    return new ProviderSettings("https://ai.mongodb.com/v1", model, dims, key, TIMEOUT, batch);
  }
}
