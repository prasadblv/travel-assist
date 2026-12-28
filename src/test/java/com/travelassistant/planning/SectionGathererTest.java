package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.externalinfo.OnlineInfo;
import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.knowledge.KnowledgeRetrieval;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Parallel section gathering: independence, timeouts, and knowledge query rules (BR2.10, BR2.11).
 */
class SectionGathererTest {

  private static final TripRequest TRIP =
      new TripRequest("Lisbon", LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 3), "foodie");

  private final OnlineInfo online = mock(OnlineInfo.class);
  private final KnowledgeRetrieval knowledge = mock(KnowledgeRetrieval.class);
  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private SectionGatherer gatherer;
  private java.util.concurrent.ExecutorService executor;

  @BeforeEach
  void setUp() {
    executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
    gatherer =
        new SectionGatherer(
            online, knowledge, executor, properties(3), meters.counter("travel-agent.tool.called"));
    Section weather =
        Section.available(
            Map.of(
                "days",
                List.of(
                    Map.of("date", "2027-04-01", "minC", 12, "maxC", 20, "description", "sun"))));
    when(online.weatherFor(eq("Lisbon"), any(), any())).thenReturn(weather);
    when(online.hotelsFor("Lisbon", 4)).thenReturn(Section.available(Map.of("hotels", List.of())));
    when(online.attractionsNear("Lisbon"))
        .thenReturn(Section.available(Map.of("attractions", List.of())));
    when(knowledge.retrieveForPlan(any(), any()))
        .thenReturn(List.of(new KnowledgeMatch("d1", "Lisbon food", "Pastel de nata", 0.8f)));
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
  }

  @Test
  void gathersAllFourCallsAndBuildsDestinationPrefixedKnowledgeQuery() {
    GatheredInfo info = gatherer.gather(TRIP, "best seafood in Lisbon", 4);

    assertThat(info.weather().unavailable()).isFalse();
    assertThat(info.knowledge()).hasSize(1);
    assertThat(info.knowledgeUnavailable()).isFalse();
    ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
    verify(knowledge).retrieveForPlan(query.capture(), eq("Lisbon"));
    assertThat(query.getValue()).isEqualTo("best seafood in Lisbon");
    assertThat(meters.counter("travel-agent.tool.called").count()).isEqualTo(3.0);
  }

  @Test
  void oneOnlineFailureDoesNotBlockTheOtherSections() {
    when(online.hotelsFor("Lisbon", 5)).thenThrow(new IllegalStateException("secret-key-1 down"));

    GatheredInfo info = gatherer.gather(TRIP, 5);

    assertThat(info.weather().unavailable()).isFalse();
    assertThat(info.attractions().unavailable()).isFalse();
    assertThat(info.hotels().unavailable()).isTrue();
    assertThat(info.hotels().reason()).contains("Hotels").doesNotContain("secret-key-1");
  }

  @Test
  void knowledgeFailureMarksKnowledgeUnavailableWithoutFailingPlan() {
    when(knowledge.retrieveForPlan(any(), any()))
        .thenThrow(new IllegalStateException("qdrant down"));

    GatheredInfo info = gatherer.gather(TRIP, "foodie", 4);

    assertThat(info.knowledgeUnavailable()).isTrue();
    assertThat(info.knowledge()).isEmpty();
    assertThat(info.weather().unavailable()).isFalse();
  }

  @Test
  void slowOnlineSourceTimesOutIntoUnavailableSection() {
    when(online.weatherFor(any(), any(), any()))
        .thenAnswer(
            call -> {
              Thread.sleep(400);
              return Section.available(Map.of());
            });
    SectionGatherer shortBound =
        new SectionGatherer(
            online,
            knowledge,
            executor,
            properties(0.08),
            meters.counter("travel-agent.tool.called"));

    GatheredInfo info = shortBound.gather(TRIP, 4);

    assertThat(info.weather().unavailable()).isTrue();
    assertThat(info.weather().reason()).contains("Weather");
  }

  @Test
  void queryFallsBackToConstraintsOrDefaultAndIsBounded() {
    assertThat(SectionGatherer.query("  ", TRIP)).isEqualTo("foodie");
    assertThat(
            SectionGatherer.query(
                null, new TripRequest("Lisbon", TRIP.startDate(), TRIP.endDate(), null)))
        .isEqualTo("travel plan");
    assertThat(SectionGatherer.query("x".repeat(700), TRIP)).hasSize(500);
  }

  @Test
  void offlineKnowledgeAndNoOnlineCallsStillReturnsSections() {
    SectionGatherer disabledKnowledge =
        new SectionGatherer(
            online, knowledge, executor, properties(1), meters.counter("travel-agent.tool.called"));
    when(online.attractionsNear("Lisbon")).thenReturn(Section.unavailable("not connected"));

    GatheredInfo info = disabledKnowledge.gather(TRIP, 2);

    assertThat(info.attractions().unavailable()).isTrue();
    assertThat(info.knowledgeUnavailable()).isFalse();
    verify(online).hotelsFor("Lisbon", 2);
    verify(online, never()).hotelsFor("Lisbon", 3);
  }

  private static PlanningProperties properties(double onlineSeconds) {
    Duration online = Duration.ofMillis((long) (onlineSeconds * 1000));
    return new PlanningProperties(online, Duration.ofSeconds(1), Duration.ofSeconds(5), 4, 30, 6);
  }
}
