package com.travelassistant.planning;

import com.travelassistant.shared.PagePosition;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage of saved plans (table {@code plan}, contract C12). Owner-scoped reads and writes set the
 * row-level security context of the transaction to the owner; the owner-check and purge scopes are
 * used only inside their narrow transactions (NFR15, V3__planning.sql).
 */
public interface PlanStore {

  /**
   * Returns the owner of a plan for the 403-or-404 decision. Reads the owner id only.
   *
   * @param planId the plan
   * @param notBefore the oldest creation time still served
   * @return the owner, or empty when the plan does not exist or is past retention
   */
  Optional<UUID> ownerOf(UUID planId, Instant notBefore);

  /**
   * Finds a plan of one owner.
   *
   * @param planId the plan
   * @param owner the owner
   * @param notBefore the oldest creation time still served
   * @return the plan, or empty when it is not this owner's or is past retention
   */
  Optional<StoredPlan> findById(UUID planId, UUID owner, Instant notBefore);

  /**
   * Inserts a new plan.
   *
   * @param plan the plan to save
   * @return the saved plan
   */
  StoredPlan insert(StoredPlan plan);

  /**
   * Updates an existing plan owned by {@code plan.ownerUserId()}.
   *
   * @param plan the new values with the existing plan id and owner
   * @return the updated plan
   */
  StoredPlan update(StoredPlan plan);

  /**
   * Deletes a plan owned by the caller. Messages that linked to it keep their text and lose the
   * plan link ({@code ON DELETE SET NULL}).
   *
   * @param planId the plan
   * @param owner the owner
   * @return true when a row was deleted
   */
  boolean delete(UUID planId, UUID owner);

  /**
   * One page of an owner's plans, newest first (FR2.4, contract cursor paging).
   *
   * @param owner the owner
   * @param notBefore the oldest creation time still served
   * @param after the position after the previous page, or null for the first page
   * @param limit the most rows to return
   * @return up to {@code limit} plans, newest first
   */
  List<StoredPlan> page(UUID owner, Instant notBefore, PagePosition after, int limit);

  /**
   * One page of an owner's plans matching destination or constraint (FR4.3, BR2.6).
   *
   * @param owner the owner
   * @param notBefore the oldest creation time still served
   * @param query the search text
   * @param after the position after the previous page, or null for the first page
   * @param limit the most rows to return
   * @return up to {@code limit} matching plans, newest first
   */
  List<StoredPlan> search(
      UUID owner, Instant notBefore, String query, PagePosition after, int limit);
}
