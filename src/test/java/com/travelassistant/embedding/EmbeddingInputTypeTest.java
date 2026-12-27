package com.travelassistant.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * The retrieval input type is part of the embedding contract (change request 3, Change 2; BR1.18):
 * every call names DOCUMENT or QUERY, the interface cannot be called without one, and both values
 * reach Voyage as the documented wire values.
 */
class EmbeddingInputTypeTest {

  private static final String KEY = TestSecrets.get("test.credentials.embedding-api-key");

  private final JsonMapper mapper = JsonMapper.builder().build();
  private EmbeddingStubProvider stub;

  @BeforeEach
  void setUp() throws IOException {
    stub = new EmbeddingStubProvider();
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void theDocumentAndQueryValuesAreTheProviderWireValues() {
    assertThat(EmbeddingInputType.DOCUMENT.wireValue()).isEqualTo("document");
    assertThat(EmbeddingInputType.QUERY.wireValue()).isEqualTo("query");
  }

  @Test
  void theInterfaceOffersOnlyTheTypedEmbedCall() throws NoSuchMethodException {
    assertThat(EmbeddingClient.class.getMethod("embed", List.class, EmbeddingInputType.class))
        .isNotNull();
    assertThatThrownBy(() -> EmbeddingClient.class.getMethod("embed", List.class))
        .isInstanceOf(NoSuchMethodException.class);
  }

  @Test
  void aCallThroughTheInterfaceStatesItsTypeAndBothTypesAreAccepted() {
    EmbeddingClient client = voyage();
    stub.queueReply(reply());
    stub.queueReply(reply());

    List<float[]> documents = client.embed(List.of("stored chunk"), EmbeddingInputType.DOCUMENT);
    List<float[]> queries = client.embed(List.of("a question"), EmbeddingInputType.QUERY);

    assertThat(documents).hasSize(1);
    assertThat(queries).hasSize(1);
  }

  @Test
  void aNullTypeIsRefusedBeforeAnyCall() {
    EmbeddingClient client = voyage();

    assertThatThrownBy(() -> client.embed(List.of("text"), null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("DOCUMENT or QUERY");
    assertThat(stub.lastRequest()).isNull();
  }

  private VoyageEmbeddingClient voyage() {
    ProviderSettings settings =
        new ProviderSettings(stub.baseUrl(), "voyage-4", 3, KEY, Duration.ofSeconds(5), 100);
    return new VoyageEmbeddingClient(settings, mapper, new EmbeddingHttpTransport());
  }

  private static String reply() {
    return "{\"object\":\"list\",\"data\":[{\"object\":\"embedding\",\"embedding\":[1,2,3],"
        + "\"index\":0}],\"model\":\"voyage-4\"}";
  }
}
