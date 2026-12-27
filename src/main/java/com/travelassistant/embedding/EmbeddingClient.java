package com.travelassistant.embedding;

import java.util.List;

/**
 * The one operation every embedding provider offers: turn texts into vectors. The adapter for the
 * configured provider (OpenAI by default, or Voyage AI for Claude chat) implements it. U4 Knowledge
 * calls it through {@link EmbeddingClientFactory}; no U1 endpoint embeds anything.
 *
 * <p>Switching provider or model changes the vector space. A collection built with one must be
 * rebuilt before another is used (see {@link EmbeddingCollections}).
 */
public interface EmbeddingClient {

  /**
   * Embeds the texts, in order. Long lists are sent in batches of the configured batch size. Every
   * call names whether the texts are documents or queries (change request 3, Change 2); the type is
   * required, so no call can omit it.
   *
   * @param texts the non-blank texts to embed
   * @param inputType whether the texts are {@link EmbeddingInputType#DOCUMENT documents} or {@link
   *     EmbeddingInputType#QUERY queries}; sent to providers that take it, ignored by the others
   * @return one vector per text, in the same order, each of {@link #dimensions()} values
   * @throws EmbeddingException with a stable code when the call fails or a vector has the wrong
   *     dimension
   * @throws IllegalArgumentException when a text is null or blank, or the input type is null
   */
  List<float[]> embed(List<String> texts, EmbeddingInputType inputType);

  /**
   * Returns the provider this client calls.
   *
   * @return the provider
   */
  EmbeddingProvider provider();

  /**
   * Returns the model name the client sends.
   *
   * @return for example {@code text-embedding-3-small}
   */
  String model();

  /**
   * Returns the configured vector dimension. Every returned vector has this many values.
   *
   * @return the dimension, for example 1536
   */
  int dimensions();
}
