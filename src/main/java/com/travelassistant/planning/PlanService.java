package com.travelassistant.planning;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.identity.Caller;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.shared.PageCursor;
import com.travelassistant.shared.PagePosition;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plan use cases for U3: generation with knowledge and online sections, owner-only reads, list and
 * search with cursor paging, update, status, available dates, and delete (FR2.1, FR2.4, FR4.1 to
 * FR4.5). Ownership is checked before every single-plan operation: unknown or expired ids give 404
 * NOT_FOUND and another owner's plan gives 403 NOT_OWNER (BR2.5, A-7). Read filtering by {@code
 * created_at >= notBefore} mirrors the 30-day retention window so purged rows are never served.
 */
@Service
public class PlanService {

  /** Retention window for plans and conversations in whole days (BR2.9, A-4). */
  public static final Duration RETENTION = Duration.ofDays(30);

  private static final Set<String> STATUSES =
      Set.of(PlanStatus.DRAFT, PlanStatus.PLANNED, PlanStatus.CANCELLED);

  private final PlanStore plans;
  private final SectionGatherer gatherer;
  private final PlanNarrator narrator;
  private final PlanningProperties properties;
  private final Clock clock;
  private final MeterRegistry meters;

  /**
   * Creates the service.
   *
   * @param plans plan persistence
   * @param gatherer parallel knowledge and online-section gatherer
   * @param narrator plan narrative writer
   * @param properties planning bounds and defaults
   * @param clock source of time
   * @param meters metrics registry
   */
  public PlanService(
      PlanStore plans,
      SectionGatherer gatherer,
      PlanNarrator narrator,
      PlanningProperties properties,
      Clock clock,
      MeterRegistry meters) {
    this.plans = plans;
    this.gatherer = gatherer;
    this.narrator = narrator;
    this.properties = properties;
    this.clock = clock;
    this.meters = meters;
  }

  /**
   * Generates and saves a plan for the caller (BR2.4, BR2.7). The trip and rating are validated
   * before any external call; a model failure raises an LLM_* refusal and saves nothing.
   *
   * @param caller the requesting user
   * @param tripInput the requested trip
   * @param minimumHotelRating minimum hotel rating, or null for the default (BR2.12)
   * @return the saved plan's details
   */
  @Transactional
  public PlanDetails createPlan(Caller caller, TripRequest tripInput, Integer minimumHotelRating) {
    String text = tripInput == null ? null : tripInput.constraints();
    return createPlan(caller, tripInput, minimumHotelRating, text);
  }

  /**
   * Generates and saves a plan with the traveller's message used as knowledge query text.
   *
   * @param caller the requesting user
   * @param tripInput the requested trip
   * @param minimumHotelRating minimum hotel rating, or null for the default
   * @param requestText the traveller's message, or null
   * @return the saved plan's details
   */
  @Transactional
  public PlanDetails createPlan(
      Caller caller, TripRequest tripInput, Integer minimumHotelRating, String requestText) {
    return createPlan(caller, tripInput, minimumHotelRating, requestText, List.of());
  }

  /**
   * Generates and saves a plan with the conversation's earlier messages as context (BR2.3) and
   * knowledge-derived attraction suggestions folded into the attractions section (AC2.2.1).
   *
   * @param caller the requesting user
   * @param tripInput the requested trip
   * @param minimumHotelRating minimum hotel rating, or null for the default
   * @param requestText the traveller's message, or null
   * @param history earlier messages of this conversation only (never other conversations); may be
   *     null
   * @return the saved plan's details
   */
  @Transactional
  public PlanDetails createPlan(
      Caller caller,
      TripRequest tripInput,
      Integer minimumHotelRating,
      String requestText,
      List<com.travelassistant.chat.ChatMessage> history) {
    if (tripInput == null) {
      throw PlanningErrors.validation("trip", "Enter the trip details.");
    }
    TripRequest trip = TripValidator.trip(tripInput, properties.maxTripDays());
    int rating = TripValidator.rating(minimumHotelRating, properties.defaultMinimumHotelRating());
    List<com.travelassistant.chat.ChatMessage> context = history == null ? List.of() : history;
    GatheredInfo gathered = gatherer.gather(trip, knowledgeContext(requestText, context), rating);
    GatheredInfo info =
        new GatheredInfo(
            gathered.weather(),
            gathered.hotels(),
            withKnowledgeAttractions(gathered.attractions(), gathered.knowledge()),
            gathered.knowledge(),
            gathered.knowledgeUnavailable());
    String narrative = narrator.narrate(trip, rating, info, context);
    PlanContent content =
        new PlanContent(
            narrative,
            info.weather(),
            info.hotels(),
            info.attractions(),
            info.knowledge(),
            info.knowledgeUnavailable());
    StoredPlan stored =
        new StoredPlan(
            UUID.randomUUID(),
            caller.userId(),
            trip.destination(),
            trip.startDate(),
            trip.endDate(),
            trip.constraints(),
            rating,
            PlanStatus.DRAFT,
            clock.instant(),
            content);
    PlanDetails saved = PlanDetails.of(plans.insert(stored));
    meters.counter("travel-agent.plan.created").increment();
    return saved;
  }

  private static String knowledgeContext(
      String requestText, List<com.travelassistant.chat.ChatMessage> history) {
    StringBuilder combined = new StringBuilder(requestText == null ? "" : requestText);
    int userMessages = 0;
    for (int i = history.size() - 1; i >= 0 && userMessages < 3; i--) {
      com.travelassistant.chat.ChatMessage earlier = history.get(i);
      if (earlier.role() == com.travelassistant.chat.MessageRole.USER
          && earlier.text() != null
          && !earlier.text().isBlank()) {
        combined.append(' ').append(earlier.text());
        userMessages++;
      }
    }
    return combined.toString().isBlank() ? null : combined.toString().strip();
  }

  /**
   * Adds attraction names found in knowledge excerpts (or document titles when an excerpt names
   * none) into the attractions section data, keeping online attractions first and preserving any
   * online-source unavailability reason as {@code onlineUnavailableReason} (AC2.2.1).
   */
  static Section withKnowledgeAttractions(
      Section onlineAttractions, List<KnowledgeMatch> knowledge) {
    if (knowledge == null || knowledge.isEmpty()) {
      return onlineAttractions;
    }
    List<Map<String, Object>> places = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    if (onlineAttractions != null
        && onlineAttractions.data().get("attractions") instanceof List<?> onlineList) {
      for (Object item : onlineList) {
        if (item instanceof Map<?, ?> map && map.get("name") != null) {
          Map<String, Object> copy = new LinkedHashMap<>();
          map.forEach((k, v) -> copy.put(String.valueOf(k), v));
          places.add(copy);
          seen.add(String.valueOf(map.get("name")).toLowerCase(java.util.Locale.ROOT));
        }
      }
    }
    List<String> sources = new ArrayList<>();
    for (KnowledgeMatch match : knowledge) {
      if (match == null) {
        continue;
      }
      List<String> names = namesInExcerpt(match.excerpt());
      if (names.isEmpty() && match.title() != null && !match.title().isBlank()) {
        names = List.of(match.title().strip());
      }
      boolean added = false;
      for (String name : names) {
        if (seen.add(name.toLowerCase(java.util.Locale.ROOT))) {
          Map<String, Object> entry = new LinkedHashMap<>();
          entry.put("name", name);
          entry.put("source", match.title());
          entry.put("origin", "knowledge");
          places.add(entry);
          added = true;
        }
      }
      if (added) {
        sources.add(match.title());
      }
    }
    if (sources.isEmpty()) {
      return onlineAttractions;
    }
    Map<String, Object> data = new LinkedHashMap<>();
    if (onlineAttractions != null) {
      data.putAll(onlineAttractions.data());
      if (onlineAttractions.unavailable() && onlineAttractions.reason() != null) {
        data.put("onlineUnavailableReason", onlineAttractions.reason());
      }
    }
    data.put("attractions", places);
    data.put("knowledgeSources", sources);
    return Section.available(data);
  }

  private static List<String> namesInExcerpt(String excerpt) {
    List<String> names = new ArrayList<>();
    if (excerpt == null || excerpt.isBlank()) {
      return names;
    }
    Matcher matcher = KNOWLEDGE_NAME.matcher(excerpt);
    while (matcher.find() && names.size() < 5) {
      String candidate = matcher.group().strip();
      if (candidate.length() >= 3 && !NAME_STOPWORDS.contains(candidate)) {
        names.add(candidate);
      }
    }
    return names;
  }

  private static final java.util.regex.Pattern KNOWLEDGE_NAME =
      java.util.regex.Pattern.compile(
          "[\\p{Lu}][\\p{L}'’-]*(?:\\s+(?:d'\\p{L}+|[\\p{Lu}][\\p{L}'’-]+)){0,3}");

  private static final Set<String> NAME_STOPWORDS =
      Set.of("The", "This", "These", "Those", "Visit", "Museums", "Museum", "Guide", "Best");

  /** Returns a plan only to its owner (BR2.5). */
  @Transactional
  public PlanDetails get(Caller caller, String planId) {
    return PlanDetails.of(requireOwnedPlan(caller, planId));
  }

  /** Returns plan details with availability and reviews (FR4.2, BR2.13). */
  @Transactional
  public PlanDetails details(Caller caller, String planId) {
    return get(caller, planId);
  }

  /** Returns the status of a caller-owned plan (FR4.5, AC3.3.1). */
  @Transactional
  public PlanStatusResponse status(Caller caller, String planId) {
    StoredPlan plan = requireOwnedPlan(caller, planId);
    return new PlanStatusResponse(plan.planId().toString(), plan.status());
  }

  /** Returns the dates of the plan's travel window (FR4.4, AC3.3.2). */
  @Transactional
  public AvailableDatesResponse availableDates(Caller caller, String planId) {
    StoredPlan plan = requireOwnedPlan(caller, planId);
    List<LocalDate> dates = plan.startDate().datesUntil(plan.endDate().plusDays(1)).toList();
    return new AvailableDatesResponse(
        plan.planId().toString(),
        new AvailableDatesResponse.TravelWindow(plan.startDate(), plan.endDate()),
        dates);
  }

  /** Lists the caller's own plans, newest first, with cursor paging (BR2.6). */
  @Transactional
  public PlanPage list(Caller caller, Integer limit, String cursor) {
    int size = PageCursor.pageSize(limit);
    PagePosition after = position(cursor);
    List<StoredPlan> found = plans.page(caller.userId(), notBefore(), after, size + 1);
    return toPage(found, size);
  }

  /** Searches the caller's own plans by destination or constraint (BR2.6, FR4.3). */
  @Transactional
  public PlanPage search(Caller caller, String q, Integer limit, String cursor) {
    String query = TripValidator.query(q);
    int size = PageCursor.pageSize(limit);
    PagePosition after = position(cursor);
    List<StoredPlan> found = plans.search(caller.userId(), notBefore(), query, after, size + 1);
    return toPage(found, size);
  }

  /** Updates a caller-owned plan (status and trip fields); null fields keep their values. */
  @Transactional
  public PlanDetails update(Caller caller, String planId, PlanUpdateRequest request) {
    StoredPlan current = requireOwnedPlan(caller, planId);
    if (request == null) {
      return PlanDetails.of(current);
    }
    TripRequest merged =
        new TripRequest(
            request.destination() != null ? request.destination() : current.destination(),
            request.startDate() != null ? request.startDate() : current.startDate(),
            request.endDate() != null ? request.endDate() : current.endDate(),
            request.constraints() != null ? request.constraints() : current.constraints());
    TripRequest checked = TripValidator.trip(merged, properties.maxTripDays());
    int rating = TripValidator.rating(request.minimumHotelRating(), current.minimumHotelRating());
    String status = request.status() == null ? current.status() : request.status().strip();
    if (!STATUSES.contains(status)) {
      throw PlanningErrors.validation(
          "status", "The plan status must be draft, planned, or cancelled.");
    }
    StoredPlan updated =
        new StoredPlan(
            current.planId(),
            current.ownerUserId(),
            checked.destination(),
            checked.startDate(),
            checked.endDate(),
            checked.constraints(),
            rating,
            status,
            current.createdAt(),
            current.content());
    return PlanDetails.of(plans.update(updated));
  }

  /** Deletes a caller-owned plan (204 on success; 403 or 404 otherwise). */
  @Transactional
  public void delete(Caller caller, String planId) {
    StoredPlan current = requireOwnedPlan(caller, planId);
    plans.delete(current.planId(), caller.userId());
  }

  private StoredPlan requireOwnedPlan(Caller caller, String planId) {
    UUID id = parseId(planId);
    Instant notBefore = notBefore();
    UUID owner =
        plans
            .ownerOf(id, notBefore)
            .orElseThrow(() -> PlanningErrors.notFound("The plan was not found."));
    if (!owner.equals(caller.userId())) {
      throw PlanningErrors.notOwner();
    }
    return plans
        .findById(id, caller.userId(), notBefore)
        .orElseThrow(() -> PlanningErrors.notFound("The plan was not found."));
  }

  private static UUID parseId(String planId) {
    try {
      return UUID.fromString(planId == null ? "" : planId.strip());
    } catch (IllegalArgumentException malformed) {
      throw PlanningErrors.notFound("The plan was not found.");
    }
  }

  private static PagePosition position(String cursor) {
    return cursor == null || cursor.isBlank() ? null : PageCursor.decode(cursor);
  }

  private static PlanPage toPage(List<StoredPlan> found, int size) {
    boolean hasMore = found.size() > size;
    List<StoredPlan> shown = hasMore ? found.subList(0, size) : found;
    List<PlanSummary> items =
        shown.stream()
            .map(
                plan ->
                    new PlanSummary(
                        plan.planId().toString(),
                        plan.destination(),
                        plan.startDate(),
                        plan.endDate(),
                        plan.status(),
                        plan.createdAt()))
            .toList();
    String nextCursor =
        hasMore
            ? PageCursor.encode(
                new PagePosition(
                    shown.get(shown.size() - 1).createdAt(), shown.get(shown.size() - 1).planId()))
            : null;
    return new PlanPage(items, nextCursor);
  }

  private Instant notBefore() {
    return clock.instant().minus(RETENTION);
  }
}
