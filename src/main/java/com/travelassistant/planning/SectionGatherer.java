package com.travelassistant.planning;

import com.travelassistant.externalinfo.OnlineInfo;
import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.knowledge.KnowledgeRetrieval;
import io.micrometer.core.instrument.Counter;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Makes the calls a plan needs in parallel (C7, C8): weather, hotels, attractions, and the
 * knowledge retrieval. Each call has its own bound (app.planning.*-timeout), so the plan waits no
 * longer than the slowest bounded call (NFR1 guard, U5 risk 7). A failed or late call never stops
 * the plan: an online source becomes an unavailable section (US5.4), and the knowledge base becomes
 * "did not answer" (AC2.2.2). The failure message is not logged: it could carry a key or a payload.
 */
@Component
public class SectionGatherer {

  private static final Logger LOG = LoggerFactory.getLogger(SectionGatherer.class);

  /** The label that names the weather source in a reason. */
  static final String WEATHER = "Weather";

  /** The label that names the hotel source in a reason. */
  static final String HOTELS = "Hotels";

  /** The label that names the attraction source in a reason. */
  static final String ATTRACTIONS = "Attractions";

  /** The label that names the knowledge base in a reason. */
  static final String KNOWLEDGE = "The travel knowledge base";

  private final OnlineInfo online;
  private final KnowledgeRetrieval knowledge;
  private final ExecutorService executor;
  private final PlanningProperties properties;
  private final Counter toolCalls;

  /**
   * Creates the gatherer.
   *
   * @param online the online-information contract (C8)
   * @param knowledge the internal knowledge retrieval (C7)
   * @param executor the executor for the parallel calls
   * @param properties the planning settings (the bounds)
   * @param toolCalls the {@code travel-agent.tool.called} counter (O1.4)
   */
  public SectionGatherer(
      OnlineInfo online,
      KnowledgeRetrieval knowledge,
      @Qualifier("planningExecutor") ExecutorService executor,
      PlanningProperties properties,
      @Qualifier("toolCalledCounter") Counter toolCalls) {
    this.online = online;
    this.knowledge = knowledge;
    this.executor = executor;
    this.properties = properties;
    this.toolCalls = toolCalls;
  }

  /**
   * Runs the four calls in parallel and waits until each has finished or timed out.
   *
   * @param trip the checked trip
   * @param rating the minimum hotel rating (AC5.2.1)
   * @return the four results; no call raises an exception to the caller
   */
  public GatheredInfo gather(TripRequest trip, int rating) {
    return gather(trip, trip.constraints(), rating);
  }

  /**
   * Runs the four calls in parallel for a trip and the traveller's request text. The knowledge
   * query uses the request text and passes the destination to C7, which embeds {@code destination +
   * ": " + request text} as QUERY (BR2.10, BR4.17).
   *
   * @param trip the checked trip
   * @param requestText the traveller's message or constraints, or null
   * @param rating the minimum hotel rating (AC5.2.1)
   * @return the four results; no call raises an exception to the caller
   */
  public GatheredInfo gather(TripRequest trip, String requestText, int rating) {
    String destination = trip.destination();
    Duration online = properties.onlineTimeout();

    CompletableFuture<Section> weather =
        bounded(
            online,
            () -> {
              toolCalls.increment();
              return orUnavailable(
                  this.online.weatherFor(destination, trip.startDate(), trip.endDate()), WEATHER);
            },
            failure -> sectionFailure(WEATHER, failure));
    CompletableFuture<Section> hotels =
        bounded(
            online,
            () -> {
              toolCalls.increment();
              return orUnavailable(this.online.hotelsFor(destination, rating), HOTELS);
            },
            failure -> sectionFailure(HOTELS, failure));
    CompletableFuture<Section> attractions =
        bounded(
            online,
            () -> {
              toolCalls.increment();
              return orUnavailable(this.online.attractionsNear(destination), ATTRACTIONS);
            },
            failure -> sectionFailure(ATTRACTIONS, failure));
    CompletableFuture<List<KnowledgeMatch>> matches =
        bounded(
            properties.knowledgeTimeout(),
            () -> knowledge.retrieveForPlan(query(requestText, trip), destination),
            failure -> knowledgeFailure(failure));

    CompletableFuture.allOf(weather, hotels, attractions, matches).join();
    List<KnowledgeMatch> found = matches.join();
    return new GatheredInfo(
        weather.join(),
        hotels.join(),
        attractions.join(),
        found == null ? List.of() : found,
        found == null);
  }

  /**
   * Runs one call on the executor with a bound. A failure or a timeout is passed to {@code
   * onFailure}, which returns the value to use instead.
   */
  private <T> CompletableFuture<T> bounded(
      Duration bound, Supplier<T> call, Function<Throwable, T> onFailure) {
    return CompletableFuture.supplyAsync(call, executor)
        .orTimeout(bound.toMillis(), TimeUnit.MILLISECONDS)
        .handle((value, failure) -> failure == null ? value : onFailure.apply(unwrap(failure)));
  }

  private static Section orUnavailable(Section section, String label) {
    return section != null ? section : Section.unavailable(label + " returned no result.");
  }

  private Section sectionFailure(String label, Throwable failure) {
    if (failure instanceof TimeoutException) {
      return Section.unavailable(label + " did not answer in time.");
    }
    LOG.warn(
        "online source failed unexpectedly: source={} error={}",
        label,
        failure.getClass().getSimpleName());
    return Section.unavailable(label + " failed unexpectedly.");
  }

  private List<KnowledgeMatch> knowledgeFailure(Throwable failure) {
    LOG.warn("knowledge retrieval did not answer: error={}", failure.getClass().getSimpleName());
    return null;
  }

  static String query(String requestText, TripRequest trip) {
    String text =
        requestText != null && !requestText.isBlank()
            ? requestText.strip()
            : trip.constraints() != null ? trip.constraints() : "travel plan";
    return text.length() > MAX_KNOWLEDGE_QUERY ? text.substring(0, MAX_KNOWLEDGE_QUERY) : text;
  }

  /** Keeps the query well below C7's 1,000-character ceiling after destination prefixing. */
  static final int MAX_KNOWLEDGE_QUERY = 500;

  private static Throwable unwrap(Throwable failure) {
    Throwable current = failure;
    while (current instanceof CompletionException && current.getCause() != null) {
      current = current.getCause();
    }
    return current;
  }
}
