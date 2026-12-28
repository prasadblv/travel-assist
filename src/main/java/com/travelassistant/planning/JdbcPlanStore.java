package com.travelassistant.planning;

import com.travelassistant.shared.PagePosition;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * PostgreSQL implementation of {@link PlanStore}. Each call sets the row-level security context of
 * its transaction first ({@code app.user_id}, or the narrow {@code owner-check} scope for owner
 * lookup), and every owner query also filters on {@code owner_user_id}. Calls join the caller's
 * transaction, so a chat reply and its saved plan are written together or not at all.
 */
@Repository
@Transactional
public class JdbcPlanStore implements PlanStore {

  private static final String COLUMNS =
      "plan_id, owner_user_id, destination, start_date, end_date, constraints, "
          + "minimum_hotel_rating, status, created_at, content";

  private static final String OWNER_PAGE =
      "SELECT " + COLUMNS + " FROM plan WHERE owner_user_id = :owner AND created_at >= :notBefore";

  private final JdbcClient jdbc;
  private final JsonMapper mapper;

  /**
   * Creates the store.
   *
   * @param jdbc the application database client
   * @param mapper the JSON mapper for the {@code content} jsonb column
   */
  public JdbcPlanStore(JdbcClient jdbc, JsonMapper mapper) {
    this.jdbc = jdbc;
    this.mapper = mapper;
  }

  @Override
  public Optional<UUID> ownerOf(UUID planId, Instant notBefore) {
    setScope("owner-check");
    try {
      return jdbc.sql(
              "SELECT owner_user_id FROM plan "
                  + "WHERE plan_id = :planId AND created_at >= :notBefore")
          .param("planId", planId)
          .param("notBefore", Timestamp.from(notBefore))
          .query((rs, rowNum) -> rs.getObject("owner_user_id", UUID.class))
          .optional();
    } finally {
      setScope("");
    }
  }

  @Override
  public Optional<StoredPlan> findById(UUID planId, UUID owner, Instant notBefore) {
    setOwner(owner);
    return jdbc.sql(
            "SELECT "
                + COLUMNS
                + " FROM plan WHERE plan_id = :planId "
                + "AND owner_user_id = :owner AND created_at >= :notBefore")
        .param("planId", planId)
        .param("owner", owner)
        .param("notBefore", Timestamp.from(notBefore))
        .query(rowMapper())
        .optional();
  }

  @Override
  public StoredPlan insert(StoredPlan plan) {
    setOwner(plan.ownerUserId());
    jdbc.sql(
            "INSERT INTO plan (plan_id, owner_user_id, destination, start_date, end_date, "
                + "constraints, minimum_hotel_rating, status, created_at, content) VALUES "
                + "(:planId, :owner, :destination, :startDate, :endDate, :constraints, "
                + ":minimumHotelRating, :status, :createdAt, CAST(:content AS jsonb))")
        .param("planId", plan.planId())
        .param("owner", plan.ownerUserId())
        .param("destination", plan.destination())
        .param("startDate", plan.startDate())
        .param("endDate", plan.endDate())
        .param("constraints", plan.constraints())
        .param("minimumHotelRating", plan.minimumHotelRating())
        .param("status", plan.status())
        .param("createdAt", Timestamp.from(plan.createdAt()))
        .param("content", mapper.writeValueAsString(plan.content()))
        .update();
    return plan;
  }

  @Override
  public StoredPlan update(StoredPlan plan) {
    setOwner(plan.ownerUserId());
    jdbc.sql(
            "UPDATE plan SET destination = :destination, start_date = :startDate, "
                + "end_date = :endDate, constraints = :constraints, "
                + "minimum_hotel_rating = :minimumHotelRating, status = :status, "
                + "content = CAST(:content AS jsonb) "
                + "WHERE plan_id = :planId AND owner_user_id = :owner")
        .param("planId", plan.planId())
        .param("owner", plan.ownerUserId())
        .param("destination", plan.destination())
        .param("startDate", plan.startDate())
        .param("endDate", plan.endDate())
        .param("constraints", plan.constraints())
        .param("minimumHotelRating", plan.minimumHotelRating())
        .param("status", plan.status())
        .param("content", mapper.writeValueAsString(plan.content()))
        .update();
    return plan;
  }

  @Override
  public boolean delete(UUID planId, UUID owner) {
    setOwner(owner);
    return jdbc.sql("DELETE FROM plan WHERE plan_id = :planId AND owner_user_id = :owner")
            .param("planId", planId)
            .param("owner", owner)
            .update()
        > 0;
  }

  @Override
  public List<StoredPlan> page(UUID owner, Instant notBefore, PagePosition after, int limit) {
    setOwner(owner);
    StringBuilder sql = new StringBuilder(OWNER_PAGE);
    if (after != null) {
      sql.append(" AND (created_at, plan_id) < (:afterCreatedAt, :afterId)");
    }
    sql.append(" ORDER BY created_at DESC, plan_id DESC LIMIT :limit");
    var query =
        jdbc.sql(sql.toString())
            .param("owner", owner)
            .param("notBefore", Timestamp.from(notBefore))
            .param("limit", limit);
    if (after != null) {
      query =
          query
              .param("afterCreatedAt", Timestamp.from(after.createdAt()))
              .param("afterId", after.id());
    }
    return query.query(rowMapper()).list();
  }

  @Override
  public List<StoredPlan> search(
      UUID owner, Instant notBefore, String query, PagePosition after, int limit) {
    StringBuilder sql =
        new StringBuilder(
            OWNER_PAGE
                + " AND (LOWER(destination) LIKE '%' || LOWER(:q) || '%'"
                + " OR LOWER(COALESCE(constraints, '')) LIKE '%' || LOWER(:q) || '%')");
    if (after != null) {
      sql.append(" AND (created_at, plan_id) < (:afterCreatedAt, :afterId)");
    }
    sql.append(" ORDER BY created_at DESC, plan_id DESC LIMIT :limit");
    setOwner(owner);
    var spec =
        jdbc.sql(sql.toString())
            .param("owner", owner)
            .param("notBefore", Timestamp.from(notBefore))
            .param("q", query)
            .param("limit", limit);
    if (after != null) {
      spec =
          spec.param("afterCreatedAt", Timestamp.from(after.createdAt()))
              .param("afterId", after.id());
    }
    return spec.query(rowMapper()).list();
  }

  private RowMapper<StoredPlan> rowMapper() {
    return (rs, rowNum) ->
        new StoredPlan(
            rs.getObject("plan_id", UUID.class),
            rs.getObject("owner_user_id", UUID.class),
            rs.getString("destination"),
            rs.getObject("start_date", java.time.LocalDate.class),
            rs.getObject("end_date", java.time.LocalDate.class),
            rs.getString("constraints"),
            rs.getInt("minimum_hotel_rating"),
            rs.getString("status"),
            rs.getTimestamp("created_at").toInstant(),
            mapper.readValue(rs.getString("content"), PlanContent.class));
  }

  private void setOwner(UUID owner) {
    setLocal("app.user_id", owner.toString());
  }

  private void setScope(String scope) {
    setLocal("app.scope", scope);
  }

  private void setLocal(String name, String value) {
    jdbc.sql("SELECT set_config(:name, :value, true)")
        .param("name", name)
        .param("value", value)
        .query(String.class)
        .single();
  }
}
