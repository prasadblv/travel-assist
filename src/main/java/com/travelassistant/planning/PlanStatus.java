package com.travelassistant.planning;

/** The three status values of a plan (contract PlanSummary.status, US3.3). */
public final class PlanStatus {

  /** Started but not finished. Reserved; no endpoint sets it in this release. */
  public static final String DRAFT = "draft";

  /** Generated and saved (AC2.4.1). */
  public static final String PLANNED = "planned";

  /** Withdrawn. Reserved; no endpoint sets it in this release. */
  public static final String CANCELLED = "cancelled";

  private PlanStatus() {}
}
