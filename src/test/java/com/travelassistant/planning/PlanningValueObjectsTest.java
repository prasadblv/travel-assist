package com.travelassistant.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.chat.MessageRole;
import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import com.travelassistant.llm.LlmErrorCode;
import com.travelassistant.shared.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Covers planning configuration guards, error mapping, plan details assembly, and DTO records. */
class PlanningValueObjectsTest {

  @Test
  void planningPropertiesRefuseUnusableValues() {
    Duration ok = Duration.ofSeconds(3);
    PlanningProperties good = new PlanningProperties(ok, ok, ok, 4, 30, 6);
    assertThat(good.defaultMinimumHotelRating()).isEqualTo(4);

    assertThatThrownBy(() -> new PlanningProperties(null, ok, ok, 4, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(Duration.ZERO, ok, ok, 4, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, Duration.ofSeconds(-1), ok, 4, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, ok, Duration.ZERO, 4, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, ok, ok, 0, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, ok, ok, 6, 30, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, ok, ok, 4, 0, 6))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new PlanningProperties(ok, ok, ok, 4, 30, -1))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void planningErrorsCarryStableContractCodes() {
    assertThat(PlanningErrors.notFound("missing").getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    ApiException notOwner = PlanningErrors.notOwner();
    assertThat(notOwner.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(notOwner.getCode()).isEqualTo("NOT_OWNER");
    assertThat(PlanningErrors.noDestination().getCode()).isEqualTo("NO_DESTINATION");

    assertModel(LlmErrorCode.LLM_TIMEOUT, HttpStatus.GATEWAY_TIMEOUT, "LLM_TIMEOUT");
    assertModel(LlmErrorCode.LLM_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE, "LLM_UNAVAILABLE");
    assertModel(LlmErrorCode.LLM_REJECTED, HttpStatus.BAD_GATEWAY, "LLM_REJECTED");
  }

  @Test
  void planDetailsBuildsNumberedDaysAndNoneFoundDefaults() {
    LocalDate start = LocalDate.of(2027, 6, 10);
    Section weather = Section.available(Map.of("note", "mild"));
    KnowledgeMatch match = new KnowledgeMatch("doc-1", "Kyoto guide", "Cherry blossoms", 0.9f);
    PlanContent content =
        new PlanContent(
            "narrative", weather, Section.unavailable("off"), weather, List.of(match), false);
    StoredPlan stored =
        new StoredPlan(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "Kyoto",
            start,
            start.plusDays(2),
            "walk",
            4,
            PlanStatus.PLANNED,
            Instant.parse("2027-01-01T00:00:00Z"),
            content);

    PlanDetails details = PlanDetails.of(stored);

    assertThat(details.planId()).isEqualTo(stored.planId().toString());
    assertThat(details.days()).extracting(PlanDetails.PlanDay::day).containsExactly(1, 2, 3);
    assertThat(details.days().get(2).date()).isEqualTo(start.plusDays(2));
    assertThat(details.availability()).isEqualTo("none found");
    assertThat(details.reviews()).isEqualTo("none found");
    assertThat(details.knowledge()).containsExactly(match);
    assertThat(details.knowledgeUnavailable()).isFalse();
    assertThat(PlanStatus.DRAFT).isEqualTo("draft");
    assertThat(PlanStatus.CANCELLED).isEqualTo("cancelled");
  }

  @Test
  void dtoRecordsExposeTheirFields() {
    Instant now = Instant.parse("2026-12-25T10:00:00Z");
    LocalDate day = LocalDate.of(2027, 1, 5);
    UUID id = UUID.randomUUID();

    AvailableDatesResponse dates =
        new AvailableDatesResponse(
            "p1", new AvailableDatesResponse.TravelWindow(day, day.plusDays(1)), List.of(day));
    assertThat(dates.availableDates()).containsExactly(day);
    assertThat(dates.travelWindow().endDate()).isEqualTo(day.plusDays(1));

    PlanSummary summary = new PlanSummary("p1", "Rome", day, day, PlanStatus.DRAFT, now);
    assertThat(new PlanPage(List.of(summary), "cursor").items()).containsExactly(summary);
    assertThat(new PlanPage(List.of(summary), null).nextCursor()).isNull();
    assertThat(new PlanStatusResponse("p1", PlanStatus.CANCELLED).status()).isEqualTo("cancelled");
    assertThat(new TripRequest("Rome", day, day, null).destination()).isEqualTo("Rome");
    assertThat(new StoredPlan(id, id, "Rome", day, day, null, 4, "draft", now, null).planId())
        .isEqualTo(id);

    ConversationPage.Item item = new ConversationPage.Item("c1", "First", now);
    assertThat(new ConversationPage(List.of(item), "next").nextCursor()).isEqualTo("next");
    assertThat(new ConversationPage(List.of(item), null).items().get(0).firstMessage())
        .isEqualTo("First");

    ConversationDetail.Message message =
        new ConversationDetail.Message(MessageRole.ASSISTANT, "answer", now, "plan-1");
    ConversationDetail detail = new ConversationDetail("c1", now, List.of(message));
    assertThat(detail.messages().get(0).planId()).isEqualTo("plan-1");
    assertThat(detail.createdAt()).isEqualTo(now);

    PlanCreateRequest create = new PlanCreateRequest("Rome", day, day, "food", 5);
    assertThat(create.toTrip().constraints()).isEqualTo("food");
    assertThat(create.minimumHotelRating()).isEqualTo(5);

    PlanUpdateRequest update = new PlanUpdateRequest("planned", "Milan", day, day, null, 3);
    assertThat(update.status()).isEqualTo("planned");
    assertThat(update.minimumHotelRating()).isEqualTo(3);

    ChatMessageRequest chat = new ChatMessageRequest("c1", "hello", 4, null);
    assertThat(chat.conversationId()).isEqualTo("c1");
    assertThat(chat.message()).isEqualTo("hello");
  }

  private static void assertModel(LlmErrorCode code, HttpStatus status, String expected) {
    ApiException mapped = PlanningErrors.fromModel(code);
    assertThat(mapped.getStatus()).isEqualTo(status);
    assertThat(mapped.getCode()).isEqualTo(expected);
    assertThat(mapped.getMessage()).doesNotContain("key");
  }
}
