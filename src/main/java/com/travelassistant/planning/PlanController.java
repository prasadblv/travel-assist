package com.travelassistant.planning;

import com.travelassistant.identity.CurrentCaller;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Saved plan endpoints under contract C3 ({@code /api/v1/travel/...}). Every endpoint requires a
 * valid Bearer token (U1 security chain) and serves only the caller's own plans (403 NOT_OWNER or
 * 404 NOT_FOUND otherwise).
 */
@RestController
@RequestMapping(path = "/api/v1/travel", produces = MediaType.APPLICATION_JSON_VALUE)
public class PlanController {

  private final PlanService plans;

  /**
   * Creates the controller.
   *
   * @param plans plan use cases
   */
  public PlanController(PlanService plans) {
    this.plans = plans;
  }

  /** Creates and saves a plan for the caller (201 Created). */
  @PostMapping(path = "/plans", consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public PlanDetails create(@RequestBody PlanCreateRequest request) {
    if (request == null) {
      throw PlanningErrors.validation("trip", "Enter the trip details.");
    }
    return plans.createPlan(
        CurrentCaller.require(), request.toTrip(), request.minimumHotelRating());
  }

  /** The caller's saved plans, newest first with cursor paging. */
  @GetMapping("/plans")
  public PlanPage list(
      @RequestParam(required = false) Integer limit,
      @RequestParam(required = false) String cursor) {
    return plans.list(CurrentCaller.require(), limit, cursor);
  }

  /** One saved plan by id, owner only (FR4.1). */
  @GetMapping("/plans/{id}")
  public PlanDetails get(@PathVariable String id) {
    return plans.get(CurrentCaller.require(), id);
  }

  /** Updates a caller-owned plan's status or trip fields. */
  @PutMapping(path = "/plans/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  public PlanDetails update(@PathVariable String id, @RequestBody PlanUpdateRequest request) {
    return plans.update(CurrentCaller.require(), id, request);
  }

  /** Deletes a caller-owned plan (204 No Content). */
  @DeleteMapping("/plans/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable String id) {
    plans.delete(CurrentCaller.require(), id);
  }

  /** Plan details including availability and reviews, owner only (FR4.2). */
  @GetMapping("/details")
  public PlanDetails details(@RequestParam(required = false) String planId) {
    return plans.details(CurrentCaller.require(), planId);
  }

  /** Searches the caller's own plans by destination or constraint (FR4.3). */
  @GetMapping("/search")
  public PlanPage search(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Integer limit,
      @RequestParam(required = false) String cursor) {
    return plans.search(CurrentCaller.require(), q, limit, cursor);
  }

  /** Available dates inside the plan's travel window (FR4.4). */
  @GetMapping("/available")
  public AvailableDatesResponse available(@RequestParam(required = false) String planId) {
    return plans.availableDates(CurrentCaller.require(), planId);
  }

  /** Status of one plan, owner only (FR4.5). */
  @GetMapping("/status")
  public PlanStatusResponse status(@RequestParam(required = false) String planId) {
    return plans.status(CurrentCaller.require(), planId);
  }
}
