package com.travelassistant.knowledge;

import com.travelassistant.embedding.EmbeddingErrorCode;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * The knowledge metrics named by NFR14 (requirements.md): {@code travel-agent.rag.search.duration},
 * {@code travel-agent.embedding.error} (tagged by the embedding error code), and {@code
 * travel-agent.vector.search.ratio}, the share of searches that returned at least one current
 * match. No metric carries text, a key, or a document id.
 */
@Component
public class KnowledgeMetrics {

  private final MeterRegistry registry;
  private final Timer searchDuration;
  private final AtomicLong searches = new AtomicLong();
  private final AtomicLong searchesWithMatches = new AtomicLong();

  /**
   * Registers the timer and the ratio gauge.
   *
   * @param registry the meter registry
   */
  public KnowledgeMetrics(MeterRegistry registry) {
    this.registry = registry;
    this.searchDuration =
        Timer.builder("travel-agent.rag.search.duration")
            .description("Time to embed a query, search the vector index, and map the matches")
            .register(registry);
    Gauge.builder("travel-agent.vector.search.ratio", this, KnowledgeMetrics::hitRatio)
        .description("Share of knowledge searches that returned at least one current match")
        .register(registry);
  }

  /**
   * Records the duration of one search.
   *
   * @param elapsed the time the search took
   */
  public void recordSearchDuration(Duration elapsed) {
    searchDuration.record(elapsed);
  }

  /**
   * Records one search and whether it returned a current match.
   *
   * @param hadMatches true when at least one current match came back
   */
  public void recordSearch(boolean hadMatches) {
    searches.incrementAndGet();
    if (hadMatches) {
      searchesWithMatches.incrementAndGet();
    }
  }

  /**
   * Counts one failed embedding call.
   *
   * @param code the embedding error code
   */
  public void recordEmbeddingError(EmbeddingErrorCode code) {
    registry.counter("travel-agent.embedding.error", "code", code.name()).increment();
  }

  /**
   * Returns the ratio of searches with a match to all searches; 0 before the first search.
   *
   * @return the ratio between 0 and 1
   */
  double hitRatio() {
    long total = searches.get();
    return total == 0 ? 0.0 : (double) searchesWithMatches.get() / total;
  }
}
