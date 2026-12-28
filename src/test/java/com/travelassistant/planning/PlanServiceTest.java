package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.identity.Caller;
import com.travelassistant.identity.Role;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.shared.ApiException;
import com.travelassistant.shared.PagePosition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Business logic of plan generation, ownership checks, paging, search, update, and delete. */
class PlanServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
  private static final UUID PLAN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");
  private static final LocalDate DAY = LocalDate.of(2027, 7, 1);

  private final PlanStore store = mock(PlanStore.class);
  private final SectionGatherer gatherer = mock(SectionGatherer.class);
  private final PlanNarrator narrator = mock(PlanNarrator.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private final PlanningProperties properties =
      new PlanningProperties(
          Duration.ofSeconds(3), Duration.ofSeconds(3), Duration.ofSeconds(10), 4, 30, 6);
  private final PlanService service =
      new PlanService(store, gatherer, narrator, properties, clock, meters);
  private final Caller caller = new Caller(OWNER, Role.TRAVELLER, "jti-1", NOW.plusSeconds(3600));

  private StoredPlan stored;

  @BeforeEach
  void setUp() {
    stored =
        new StoredPlan(
            PLAN_ID,
            OWNER,
            "Rome",
            DAY,
            DAY.plusDays(2),
            "food",
            4,
            PlanStatus.DRAFT,
            NOW,
            new PlanContent(
                "narrative",
                Section.unavailable("off"),
                Section.unavailable("off"),
                Section.unavailable("off"),
                List.of(),
                true));
  }

  private void stubOwnerAndPlan() {
    when(store.ownerOf(PLAN_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OWNER));
    when(store.findById(PLAN_ID, OWNER, NOW.minus(Duration.ofDays(30))))
        .thenReturn(Optional.of(stored));
  }

  @Test
  void createPlanValidatesGathersNarratesAndSavesDraft() {
    TripRequest trip = new TripRequest(" Rome ", DAY, DAY.plusDays(1), "walk");
    GatheredInfo info =
        new GatheredInfo(
            Section.available(java.util.Map.of("days", List.of())),
            Section.unavailable("off"),
            Section.unavailable("off"),
            List.of(new KnowledgeMatch("d1", "Guide", "tip", 0.7f)),
            false);
    when(gatherer.gather(any(), eq("walk"), eq(4))).thenReturn(info);
    when(narrator.narrate(any(), eq(4), any(GatheredInfo.class), any()))
        .thenReturn("Generated plan");
    when(store.insert(any())).thenAnswer(call -> call.getArgument(0));

    PlanDetails result = service.createPlan(caller, trip, null);

    assertThat(result.destination()).isEqualTo("Rome");
    assertThat(result.minimumHotelRating()).isEqualTo(4);
    assertThat(result.status()).isEqualTo(PlanStatus.DRAFT);
    assertThat(result.days()).hasSize(2);
    assertThat(result.narrative()).isEqualTo("Generated plan");
    verify(store).insert(any(StoredPlan.class));
    assertThat(meters.counter("travel-agent.plan.created").count()).isEqualTo(1.0);
  }

  @Test
  void createPlanRefusesNullTripBadRatingAndModelFailureWithoutSaving() {
    assertThatThrownBy(() -> service.createPlan(caller, null, null))
        .isInstanceOf(ApiException.class);
    assertThatThrownBy(() -> service.createPlan(caller, new TripRequest("Rome", DAY, DAY, null), 9))
        .isInstanceOfSatisfying(
            ApiException.class, e -> assertThat(e.getCode()).isEqualTo("VALIDATION_FAILED"));
    when(gatherer.gather(any(), any(), org.mockito.ArgumentMatchers.anyInt()))
        .thenReturn(
            new GatheredInfo(
                Section.unavailable("off"),
                Section.unavailable("off"),
                Section.unavailable("off"),
                List.of(),
                true));
    when(narrator.narrate(any(), org.mockito.ArgumentMatchers.anyInt(), any(), any()))
        .thenThrow(PlanningErrors.fromModel(com.travelassistant.llm.LlmErrorCode.LLM_TIMEOUT));

    assertThatThrownBy(() -> service.createPlan(caller, new TripRequest("Rome", DAY, DAY, null), 3))
        .isInstanceOfSatisfying(
            ApiException.class, e -> assertThat(e.getCode()).isEqualTo("LLM_TIMEOUT"));
    verify(store, never()).insert(any());
  }

  @Test
  @SuppressWarnings("unchecked")
  void createPlanPassesConversationHistoryToGathererAndNarrator() {
    TripRequest trip = new TripRequest("Paris", DAY, DAY.plusDays(2), null);
    List<com.travelassistant.chat.ChatMessage> history =
        List.of(
            new com.travelassistant.chat.ChatMessage(
                com.travelassistant.chat.MessageRole.USER, "I love impressionist museums", NOW),
            new com.travelassistant.chat.ChatMessage(
                com.travelassistant.chat.MessageRole.ASSISTANT, "Noted", NOW),
            new com.travelassistant.chat.ChatMessage(
                com.travelassistant.chat.MessageRole.USER, "Prefer quiet mornings", NOW));
    GatheredInfo gathered =
        new GatheredInfo(
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.unavailable("off"),
            List.of(),
            true);
    when(gatherer.gather(eq(trip), any(String.class), eq(4))).thenReturn(gathered);
    when(narrator.narrate(eq(trip), eq(4), any(GatheredInfo.class), eq(history)))
        .thenReturn("Contextual narrative");
    when(store.insert(any())).thenAnswer(call -> call.getArgument(0));

    PlanDetails result = service.createPlan(caller, trip, 4, "Plan Paris", history);

    assertThat(result.narrative()).isEqualTo("Contextual narrative");
    verify(narrator).narrate(eq(trip), eq(4), any(GatheredInfo.class), eq(history));
    org.mockito.ArgumentCaptor<String> query = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(gatherer).gather(eq(trip), query.capture(), eq(4));
    assertThat(query.getValue())
        .contains("Plan Paris")
        .contains("Prefer quiet mornings")
        .contains("impressionist museums");
  }

  @Test
  @SuppressWarnings("unchecked")
  void knowledgeMuseumNamesLandInAttractionsSectionAndNarrativeData() {
    TripRequest trip = new TripRequest("Paris", DAY, DAY.plusDays(2), null);
    KnowledgeMatch match =
        new KnowledgeMatch(
            "doc-museums",
            "Three Paris museums",
            "Louvre, Musée d'Orsay, and Centre Pompidou are essential museums.",
            0.95f);
    GatheredInfo gathered =
        new GatheredInfo(
            Section.unavailable("off"),
            Section.unavailable("off"),
            Section.available(Map.of("attractions", List.of(Map.of("name", "Online Place")))),
            List.of(match),
            false);
    when(gatherer.gather(any(), any(), eq(4))).thenReturn(gathered);
    when(narrator.narrate(any(), eq(4), any(GatheredInfo.class), any()))
        .thenAnswer(
            call -> {
              GatheredInfo passed = call.getArgument(2);
              return PlanNarrator.plainNarrative(trip, passed);
            });
    when(store.insert(any())).thenAnswer(call -> call.getArgument(0));

    PlanDetails result = service.createPlan(caller, trip, 4, "Trip to Paris", List.of());

    List<Object> names = new ArrayList<>();
    for (Object entry : (List<?>) result.attractions().data().get("attractions")) {
      names.add(((Map<?, ?>) entry).get("name"));
    }
    assertThat(names).anyMatch(n -> String.valueOf(n).contains("Louvre"));
    assertThat(names).contains("Online Place");
    assertThat(result.attractions().unavailable()).isFalse();
    assertThat(result.narrative()).contains("Louvre");

    // Fallback to document title when excerpt has no capitalized names; empty knowledge keeps
    // online.
    Section fallback =
        PlanService.withKnowledgeAttractions(
            Section.unavailable("online off"),
            List.of(new KnowledgeMatch("d2", "Museo del Prado", "open daily", 0.6f)));
    assertThat(fallback.data().get("onlineUnavailableReason")).isEqualTo("online off");
    assertThat(fallback.data().get("attractions").toString()).contains("Museo del Prado");

    Section unchanged = PlanService.withKnowledgeAttractions(Section.unavailable("off"), List.of());
    assertThat(unchanged.unavailable()).isTrue();
  }

  @Test
  void readsEnforceOwnerAndNotFoundRules() {
    stubOwnerAndPlan();
    assertThat(service.get(caller, PLAN_ID.toString()).planId()).isEqualTo(PLAN_ID.toString());
    assertThat(service.details(caller, PLAN_ID.toString()).availability()).isEqualTo("none found");
    assertThat(service.status(caller, PLAN_ID.toString()).status()).isEqualTo(PlanStatus.DRAFT);
    assertThat(service.availableDates(caller, PLAN_ID.toString()).availableDates()).hasSize(3);

    assertCode(() -> service.get(caller, "bad-id"), HttpStatus.NOT_FOUND, "NOT_FOUND");
    assertCode(() -> service.get(caller, null), HttpStatus.NOT_FOUND, "NOT_FOUND");

    when(store.ownerOf(PLAN_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.empty());
    assertCode(() -> service.get(caller, PLAN_ID.toString()), HttpStatus.NOT_FOUND, "NOT_FOUND");

    when(store.ownerOf(PLAN_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OTHER));
    assertCode(() -> service.get(caller, PLAN_ID.toString()), HttpStatus.FORBIDDEN, "NOT_OWNER");
    assertCode(
        () -> service.details(caller, PLAN_ID.toString()), HttpStatus.FORBIDDEN, "NOT_OWNER");
    assertCode(() -> service.status(caller, PLAN_ID.toString()), HttpStatus.FORBIDDEN, "NOT_OWNER");
    assertCode(
        () -> service.availableDates(caller, PLAN_ID.toString()),
        HttpStatus.FORBIDDEN,
        "NOT_OWNER");
  }

  @Test
  void ownedLookupReturns404WhenPlanVanishesBeforeFetch() {
    when(store.ownerOf(PLAN_ID, NOW.minus(Duration.ofDays(30)))).thenReturn(Optional.of(OWNER));
    when(store.findById(PLAN_ID, OWNER, NOW.minus(Duration.ofDays(30))))
        .thenReturn(Optional.empty());
    assertCode(() -> service.get(caller, PLAN_ID.toString()), HttpStatus.NOT_FOUND, "NOT_FOUND");
  }

  @Test
  void listAndSearchPageResultsAndValidatePagingInputs() {
    StoredPlan second =
        new StoredPlan(
            UUID.fromString("00000000-0000-0000-0000-0000000000ff"),
            OWNER,
            "Milan",
            DAY,
            DAY,
            null,
            4,
            PlanStatus.PLANNED,
            NOW.minusSeconds(10),
            stored.content());
    when(store.page(eq(OWNER), any(), org.mockito.ArgumentMatchers.isNull(), eq(2)))
        .thenReturn(List.of(stored, second));
    when(store.page(eq(OWNER), any(), any(PagePosition.class), eq(2))).thenReturn(List.of(stored));

    PlanPage first = service.list(caller, 1, null);
    assertThat(first.items()).hasSize(1);
    assertThat(first.nextCursor()).isNotBlank();

    PlanPage next = service.list(caller, 1, first.nextCursor());
    assertThat(next.items()).hasSize(1);
    assertThat(next.nextCursor()).isNull();

    when(store.search(eq(OWNER), any(), eq("milan"), org.mockito.ArgumentMatchers.isNull(), eq(21)))
        .thenReturn(List.of(second));
    assertThat(service.search(caller, "milan", null, null).items().get(0).destination())
        .isEqualTo("Milan");

    assertCode(() -> service.list(caller, 0, null), HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
    assertCode(() -> service.list(caller, 101, null), HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
    assertCode(() -> service.list(caller, 10, "@@bad@@"), HttpStatus.BAD_REQUEST, "INVALID_CURSOR");
    assertCode(
        () -> service.search(caller, "  ", null, null),
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED");
  }

  @Test
  void updateMergesFieldsAndValidatesStatusAndDates() {
    stubOwnerAndPlan();
    when(store.update(any())).thenAnswer(call -> call.getArgument(0));

    PlanDetails unchanged = service.update(caller, PLAN_ID.toString(), null);
    assertThat(unchanged.destination()).isEqualTo("Rome");

    PlanDetails updated =
        service.update(
            caller,
            PLAN_ID.toString(),
            new PlanUpdateRequest(
                "planned", " Florence ", DAY.plusDays(1), DAY.plusDays(5), "art", 5));
    assertThat(updated.status()).isEqualTo("planned");
    assertThat(updated.destination()).isEqualTo("Florence");
    assertThat(updated.minimumHotelRating()).isEqualTo(5);
    assertThat(updated.days()).hasSize(5);

    assertCode(
        () ->
            service.update(
                caller,
                PLAN_ID.toString(),
                new PlanUpdateRequest("archived", null, null, null, null, null)),
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED");
    assertCode(
        () ->
            service.update(
                caller,
                PLAN_ID.toString(),
                new PlanUpdateRequest(null, null, null, DAY.minusDays(2), null, null)),
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED");
  }

  @Test
  void deleteRemovesOnlyOwnedPlans() {
    stubOwnerAndPlan();
    when(store.delete(PLAN_ID, OWNER)).thenReturn(true);
    service.delete(caller, PLAN_ID.toString());
    verify(store).delete(PLAN_ID, OWNER);

    assertCode(() -> service.delete(caller, "nope"), HttpStatus.NOT_FOUND, "NOT_FOUND");
    verify(store, org.mockito.Mockito.times(1)).delete(any(), any());
    assertThat(new PagePosition(NOW, PLAN_ID)).isNotNull();
  }

  private static void assertCode(Runnable action, HttpStatus status, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getStatus()).isEqualTo(status);
              assertThat(refusal.getCode()).isEqualTo(code);
            });
  }
}
