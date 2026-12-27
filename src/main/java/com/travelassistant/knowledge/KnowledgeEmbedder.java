package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingClientFactory;
import com.travelassistant.embedding.EmbeddingException;
import com.travelassistant.embedding.EmbeddingInputType;
import com.travelassistant.shared.ApiException;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Embeds texts for the knowledge base through the configured provider (BR1.17, BR1.18). Every call
 * names its input type; the knowledge base never calls the provider without one (BR4.6). A failed
 * call is counted by its code and refused as {@code EMBEDDING_UNAVAILABLE} (BR4.16).
 */
@Component
public class KnowledgeEmbedder {

  private final EmbeddingClientFactory factory;
  private final KnowledgeMetrics metrics;

  /**
   * Creates the embedder.
   *
   * @param factory the embedding factory, holding the chosen provider
   * @param metrics the metrics that count failures
   */
  public KnowledgeEmbedder(EmbeddingClientFactory factory, KnowledgeMetrics metrics) {
    this.factory = factory;
    this.metrics = metrics;
  }

  /**
   * Embeds the texts with the given input type.
   *
   * @param texts the texts, non-blank
   * @param inputType {@link EmbeddingInputType#DOCUMENT} for stored chunks, {@link
   *     EmbeddingInputType#QUERY} for questions
   * @return one vector per text, in order
   * @throws ApiException 503 EMBEDDING_UNAVAILABLE when the provider fails
   */
  public List<float[]> embed(List<String> texts, EmbeddingInputType inputType) {
    try {
      return factory.client().embed(texts, inputType);
    } catch (EmbeddingException failure) {
      metrics.recordEmbeddingError(failure.code());
      throw KnowledgeErrors.embeddingUnavailable();
    }
  }
}
