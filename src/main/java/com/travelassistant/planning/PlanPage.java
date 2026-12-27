package com.travelassistant.planning;

import java.util.List;

/**
 * One page of plans, newest first (contract PlanPage, cursor paging).
 *
 * @param items the plans on this page
 * @param nextCursor the cursor of the next page, or null on the last page
 */
public record PlanPage(List<PlanSummary> items, String nextCursor) {}
