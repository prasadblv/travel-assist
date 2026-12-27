package com.travelassistant.embedding;

import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The OpenAI embeddings adapter (POST {@code /v1/embeddings}, Bearer key, {@code dimensions} to set
 * the output size). The default provider; {@code text-embedding-3-small} at 1,536 dimensions is the
 * project's required model (requirements.md, Technical). Verified against the OpenAI API reference
 * on 2026-12-25 (code-summary.md).
 */
public final class OpenAiEmbeddingClient extends AbstractEmbeddingClient {

  /**
   * Creates the adapter.
   *
   * @param settings the validated {@code app.embedding.openai} settings
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  OpenAiEmbeddingClient(
      ProviderSettings settings, JsonMapper mapper, EmbeddingHttpTransport transport) {
    super(EmbeddingProvider.OPENAI, settings, mapper, transport);
  }

  @Override
  protected String dimensionField() {
    return "dimensions";
  }

  /**
   * Ignores the input type. The OpenAI embeddings endpoint has no input-type field, and sending an
   * unknown field could be refused, so the body carries none (change request 3, Change 2). The
   * caller's DOCUMENT or QUERY choice still matters for U4: a retrieval contract that needs the
   * distinction must use a provider that takes it (code-summary.md).
   */
  @Override
  protected void addInputType(ObjectNode root, EmbeddingInputType inputType) {
    // Intentionally empty: see the Javadoc above.
  }
}
