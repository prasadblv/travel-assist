package com.travelassistant.embedding;

/**
 * Whether the texts of one embedding call are documents to be stored or queries to be matched
 * (change request 3, Change 2). Retrieval models vectorise the two differently, so every call names
 * one: {@link EmbeddingClient#embed(java.util.List, EmbeddingInputType)} takes it as a required
 * argument. The choice is part of the retrieval contract for U4 (functional-design/rules.md,
 * BR1.18).
 *
 * <p>Voyage AI sends it as the {@code input_type} field with the value {@code document} or {@code
 * query} (docs.voyageai.com/docs/embeddings, checked 2026-12-25). The OpenAI embeddings endpoint
 * has no such field, so the OpenAI adapter ignores it (code-summary.md).
 */
public enum EmbeddingInputType {
  /** Texts stored for later retrieval, for example the chunks of an uploaded document. */
  DOCUMENT("document"),
  /** Texts a user searches with, for example a question put to the knowledge base. */
  QUERY("query");

  private final String wireValue;

  EmbeddingInputType(String wireValue) {
    this.wireValue = wireValue;
  }

  /**
   * Returns the value sent to a provider that takes an input type.
   *
   * @return {@code document} or {@code query}
   */
  public String wireValue() {
    return wireValue;
  }
}
