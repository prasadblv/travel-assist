package com.travelassistant.planning;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.identity.Caller;
import com.travelassistant.identity.CallerAuthentication;
import com.travelassistant.identity.Role;
import com.travelassistant.shared.GlobalExceptionHandler;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Standalone MockMvc checks of the plan and conversation controller routes and shapes. */
class PlanningControllersTest {

  private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
  private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final LocalDate DAY = LocalDate.of(2027, 8, 10);

  private PlanService plans;
  private ConversationQueryService conversations;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    plans = mock(PlanService.class);
    conversations = mock(ConversationQueryService.class);
    mockMvc =
        MockMvcBuilders.standaloneSetup(
                new PlanController(plans), new ConversationController(conversations))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    Caller caller = new Caller(OWNER, Role.TRAVELLER, "jti", NOW.plus(Duration.ofHours(1)));
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));
  }

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  private static PlanDetails sampleDetails() {
    Section off = Section.unavailable("off");
    return new PlanDetails(
        "p1",
        "Kyoto",
        DAY,
        DAY.plusDays(1),
        PlanStatus.DRAFT,
        List.of(new PlanDetails.PlanDay(1, DAY), new PlanDetails.PlanDay(2, DAY.plusDays(1))),
        off,
        off,
        off,
        "none found",
        "none found",
        4,
        null,
        "narrative",
        List.of(),
        false,
        NOW);
  }

  @Test
  void planCrudAndQueryRoutesMapCorrectly() throws Exception {
    PlanDetails details = sampleDetails();
    when(plans.createPlan(any(), any(), eq(5))).thenReturn(details);
    when(plans.get(any(), eq("p1"))).thenReturn(details);
    when(plans.details(any(), eq("p1"))).thenReturn(details);
    when(plans.list(any(), any(), any()))
        .thenReturn(
            new PlanPage(
                List.of(new PlanSummary("p1", "Kyoto", DAY, DAY, PlanStatus.DRAFT, NOW)), null));
    when(plans.search(any(), eq("Kyoto"), any(), any())).thenReturn(new PlanPage(List.of(), null));
    when(plans.update(any(), eq("p1"), any())).thenReturn(details);
    when(plans.status(any(), eq("p1"))).thenReturn(new PlanStatusResponse("p1", PlanStatus.DRAFT));
    when(plans.availableDates(any(), eq("p1")))
        .thenReturn(
            new AvailableDatesResponse(
                "p1", new AvailableDatesResponse.TravelWindow(DAY, DAY.plusDays(1)), List.of(DAY)));

    mockMvc
        .perform(
            post("/api/v1/travel/plans")
                .contentType("application/json")
                .content(
                    "{\"destination\":\"Kyoto\",\"startDate\":\"2027-08-10\",\"endDate\":\"2027-08-11\",\"minimumHotelRating\":5}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.destination").value("Kyoto"));

    mockMvc
        .perform(get("/api/v1/travel/plans").param("limit", "10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].planId").value("p1"));
    mockMvc.perform(get("/api/v1/travel/plans/p1")).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/travel/details").param("planId", "p1")).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/travel/search").param("q", "Kyoto")).andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/travel/status").param("planId", "p1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("draft"));
    mockMvc
        .perform(get("/api/v1/travel/available").param("planId", "p1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.availableDates").isArray());

    mockMvc
        .perform(
            put("/api/v1/travel/plans/p1")
                .contentType("application/json")
                .content("{\"status\":\"planned\"}"))
        .andExpect(status().isOk());

    mockMvc.perform(delete("/api/v1/travel/plans/p1")).andExpect(status().isNoContent());
  }

  @Test
  void nullCreateBodyAndRefusalsMapToProblemDetails() throws Exception {
    when(plans.get(any(), eq("other"))).thenThrow(PlanningErrors.notOwner());
    mockMvc
        .perform(post("/api/v1/travel/plans").contentType("application/json").content("null"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/v1/travel/plans/other"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("NOT_OWNER"));
  }

  @Test
  void conversationRoutesReturnPagesAndDetails() throws Exception {
    when(conversations.list(any(), any(), any()))
        .thenReturn(
            new ConversationPage(List.of(new ConversationPage.Item("c1", "Hello", NOW)), null));
    when(conversations.get(any(), eq("c1")))
        .thenReturn(new ConversationDetail("c1", NOW, List.of()));

    mockMvc
        .perform(get("/api/v1/conversations"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].conversationId").value("c1"));
    mockMvc
        .perform(get("/api/v1/conversations/c1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.conversationId").value("c1"));
    mockMvc.perform(get("/api/v1/travel/conversations/c1")).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/travel/conversations")).andExpect(status().isOk());
  }
}
