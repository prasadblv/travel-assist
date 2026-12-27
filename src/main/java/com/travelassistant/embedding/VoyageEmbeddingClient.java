package com.travelassistant.embedding;

import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The Voyage AI embeddings adapter (POST {@code https://ai.mongodb.com/v1/embeddings}, Bearer key,
 * {@code output_dimension} to set the output size). Offered for users of Claude chat, because
 * Anthropic has no embeddings API and recommends Voyage AI. {@code voyage-4} at 1,024 dimensions is
 * the default; the previous {@code api.voyageai.com} endpoint is replaced by the Atlas Embedding
 * and Reranking API endpoint (migration guide, checked 2026-12-25; code-summary.md).
 */
public final class VoyageEmbeddingClient extends AbstractEmbeddingClient {

  /**
   * Creates the adapter.
   *
   * @param settings the validated {@code app.embedding.voyage} settings
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  VoyageEmbeddingClient(
      ProviderSettings settings, JsonMapper mapper, EmbeddingHttpTransport transport) {
    super(EmbeddingProvider.VOYAGE, settings, mapper, transport);
  }

  @Override
  protected String dimensionField() {
    return "output_dimension";
  }

  /**
   * Sends {@code input_type} as {@code document} or {@code query} (change request 3, Change 2;
   * docs.voyageai.com/docs/embeddings). Voyage embeds the two with different prompts, so the field
   * is required for retrieval and sent on every call.
   */
  @Override
  protected void addInputType(ObjectNode root, EmbeddingInputType inputType) {
    root.put("input_type", inputType.wireValue());
  }
}
