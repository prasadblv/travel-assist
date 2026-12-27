package com.travelassistant.knowledge;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration under {@code app.knowledge} (unit u4-knowledge). Every value that the requirements
 * leave open is a stated default here (decisions in code-summary.md). Startup refuses an unusable
 * combination.
 *
 * @param collectionBase base name of the vector collection; the provider, model and dimension are
 *     appended (BR1.17)
 * @param startupCheck whether startup creates or checks the collection (BR4.9)
 * @param qdrant the Qdrant connection
 * @param chunkSize characters per chunk (BR4.7)
 * @param chunkOverlap characters shared by consecutive chunks (BR4.7)
 * @param maxUploadBytes largest accepted document in bytes (BR4.3)
 * @param defaultTopK matches returned by the administrator test when no top k is given (BR4.13)
 * @param maxTopK largest top k accepted (BR4.13)
 * @param planTopK matches returned to Planning for a plan (BR4.17)
 * @param excerptCharacters characters of chunk text returned as an excerpt (BR4.15)
 */
@ConfigurationProperties(prefix = "app.knowledge")
public record KnowledgeProperties(
    String collectionBase,
    boolean startupCheck,
    Qdrant qdrant,
    int chunkSize,
    int chunkOverlap,
    long maxUploadBytes,
    int defaultTopK,
    int maxTopK,
    int planTopK,
    int excerptCharacters) {

  /** Compact constructor: refuses values that would break chunking or retrieval at runtime. */
  public KnowledgeProperties {
    if (collectionBase == null || collectionBase.isBlank()) {
      throw new IllegalStateException("app.knowledge.collection-base must be set.");
    }
    if (chunkSize < 1 || chunkOverlap < 0 || chunkOverlap >= chunkSize) {
      throw new IllegalStateException(
          "app.knowledge.chunk-overlap must be at least 0 and below chunk-size. "
              + "The application will not start.");
    }
    if (maxUploadBytes < 1) {
      throw new IllegalStateException("app.knowledge.max-upload-bytes must be positive.");
    }
    if (defaultTopK < 1 || maxTopK < defaultTopK || planTopK < 1 || planTopK > maxTopK) {
      throw new IllegalStateException(
          "app.knowledge top-k settings must satisfy 1 <= default-top-k <= max-top-k and "
              + "1 <= plan-top-k <= max-top-k. The application will not start.");
    }
    if (excerptCharacters < 1) {
      throw new IllegalStateException("app.knowledge.excerpt-characters must be positive.");
    }
  }

  /**
   * Qdrant connection settings.
   *
   * @param url base URL of the Qdrant REST API, for example {@code http://qdrant:6333}
   * @param apiKey optional API key sent as the {@code api-key} header; never logged
   * @param timeout time allowed for one request
   */
  public record Qdrant(String url, String apiKey, Duration timeout) {

    /**
     * Prints the settings without the API key.
     *
     * @return a safe summary
     */
    @Override
    public String toString() {
      return "Qdrant[url=" + url + ", apiKey=<redacted>, timeout=" + timeout + "]";
    }
  }
}
