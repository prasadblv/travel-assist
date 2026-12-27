package com.travelassistant.chat;

import com.travelassistant.shared.PagePosition;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL implementation of {@link ConversationStore}. Each call sets the row-level security
 * context of its transaction first (app.user_id, or the narrow owner-check scope), so the policies
 * in V3__planning.sql apply to it. Calls join the caller's transaction, so a chat exchange is
 * written all or nothing (BR1.13).
 */
@Repository
@Transactional
public class JdbcConversationStore implements ConversationStore {

  private static final String FIRST_MESSAGE =
      "(SELECT m.text FROM conversation_message m "
          + "WHERE m.conversation_id = c.conversation_id AND m.role = 'USER' "
          + "ORDER BY m.message_seq LIMIT 1)";

  private final JdbcClient jdbc;

  /**
   * Creates the store.
   *
   * @param jdbc the application database client
   */
  public JdbcConversationStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<UUID> ownerOf(UUID conversationId, Instant notBefore) {
    setScope("owner-check");
    try {
      return jdbc.sql(
              "SELECT owner_user_id FROM conversation "
                  + "WHERE conversation_id = :conversationId AND created_at >= :notBefore")
          .param("conversationId", conversationId)
          .param("notBefore", Timestamp.from(notBefore))
          .query((rs, rowNum) -> rs.getObject("owner_user_id", UUID.class))
          .optional();
    } finally {
      setScope("");
    }
  }

  @Override
  public Optional<Conversation> find(UUID conversationId, UUID owner, Instant notBefore) {
    setOwner(owner);
    return jdbc.sql(
            "SELECT conversation_id, owner_user_id, created_at FROM conversation "
                + "WHERE conversation_id = :conversationId AND owner_user_id = :ownerUserId "
                + "AND created_at >= :notBefore")
        .param("conversationId", conversationId)
        .param("ownerUserId", owner)
        .param("notBefore", Timestamp.from(notBefore))
        .query(
            (rs, rowNum) ->
                new Conversation(
                    rs.getObject("conversation_id", UUID.class),
                    rs.getObject("owner_user_id", UUID.class),
                    rs.getTimestamp("created_at").toInstant()))
        .optional();
  }

  @Override
  public Optional<Conversation> find(UUID conversationId) {
    setScope("owner-check");
    try {
      return jdbc.sql(
              "SELECT conversation_id, owner_user_id, created_at FROM conversation "
                  + "WHERE conversation_id = :conversationId")
          .param("conversationId", conversationId)
          .query(
              (rs, rowNum) ->
                  new Conversation(
                      rs.getObject("conversation_id", UUID.class),
                      rs.getObject("owner_user_id", UUID.class),
                      rs.getTimestamp("created_at").toInstant()))
          .optional();
    } finally {
      setScope("");
    }
  }

  @Override
  public Conversation create(UUID owner, Instant createdAt) {
    setOwner(owner);
    UUID conversationId = UUID.randomUUID();
    jdbc.sql(
            "INSERT INTO conversation (conversation_id, owner_user_id, created_at) "
                + "VALUES (:conversationId, :ownerUserId, :createdAt)")
        .param("conversationId", conversationId)
        .param("ownerUserId", owner)
        .param("createdAt", Timestamp.from(createdAt))
        .update();
    return new Conversation(conversationId, owner, createdAt);
  }

  @Override
  public void appendMessage(
      UUID owner, UUID conversationId, MessageRole role, String text, Instant sentAt, UUID planId) {
    setOwner(owner);
    jdbc.sql(
            "INSERT INTO conversation_message (conversation_id, role, text, sent_at, plan_id) "
                + "VALUES (:conversationId, :role, :text, :sentAt, :planId)")
        .param("conversationId", conversationId)
        .param("role", role.name())
        .param("text", text)
        .param("sentAt", Timestamp.from(sentAt))
        .param("planId", planId, Types.OTHER)
        .update();
  }

  @Override
  public void appendMessage(UUID conversationId, MessageRole role, String text, Instant sentAt) {
    Optional<UUID> owner = ownerOf(conversationId, Instant.EPOCH);
    if (owner.isEmpty()) {
      throw new IllegalArgumentException("Conversation not found");
    }
    appendMessage(owner.get(), conversationId, role, text, sentAt, null);
  }

  @Override
  public List<ChatMessage> messages(UUID owner, UUID conversationId) {
    setOwner(owner);
    return jdbc.sql(MESSAGES_OF_OWNER + " ORDER BY m.message_seq")
        .param("conversationId", conversationId)
        .param("owner", owner)
        .query(MESSAGE_ROW)
        .list();
  }

  @Override
  public List<ChatMessage> recentMessages(UUID owner, UUID conversationId, int limit) {
    setOwner(owner);
    List<ChatMessage> newestFirst =
        jdbc.sql(MESSAGES_OF_OWNER + " ORDER BY m.message_seq DESC LIMIT :limit")
            .param("conversationId", conversationId)
            .param("owner", owner)
            .param("limit", limit)
            .query(MESSAGE_ROW)
            .list();
    List<ChatMessage> oldestFirst = new ArrayList<>(newestFirst);
    Collections.reverse(oldestFirst);
    return oldestFirst;
  }

  @Override
  public List<ConversationSummary> page(
      UUID owner, Instant notBefore, PagePosition after, int limit) {
    setOwner(owner);
    StringBuilder sql =
        new StringBuilder(
            "SELECT c.conversation_id, c.created_at, "
                + FIRST_MESSAGE
                + " AS first_message FROM conversation c "
                + "WHERE c.owner_user_id = :owner AND c.created_at >= :notBefore");
    if (after != null) {
      sql.append(" AND (c.created_at, c.conversation_id) < (:afterCreatedAt, :afterId)");
    }
    sql.append(" ORDER BY c.created_at DESC, c.conversation_id DESC LIMIT :limit");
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
    return query
        .query(
            (rs, rowNum) ->
                new ConversationSummary(
                    rs.getObject("conversation_id", UUID.class),
                    rs.getString("first_message") == null ? "" : rs.getString("first_message"),
                    rs.getTimestamp("created_at").toInstant()))
        .list();
  }

  @Override
  public int purgeCreatedBefore(Instant cutoff) {
    setScope("purge");
    try {
      return jdbc.sql("DELETE FROM conversation WHERE created_at < :cutoff")
          .param("cutoff", Timestamp.from(cutoff))
          .update();
    } finally {
      setScope("");
    }
  }

  private static final String MESSAGES_OF_OWNER =
      "SELECT m.role, m.text, m.sent_at, m.plan_id FROM conversation_message m "
          + "JOIN conversation c ON c.conversation_id = m.conversation_id "
          + "WHERE m.conversation_id = :conversationId AND c.owner_user_id = :owner";

  private static final org.springframework.jdbc.core.RowMapper<ChatMessage> MESSAGE_ROW =
      (rs, rowNum) ->
          new ChatMessage(
              MessageRole.valueOf(rs.getString("role")),
              rs.getString("text"),
              rs.getTimestamp("sent_at").toInstant(),
              rs.getObject("plan_id", UUID.class));

  private void setOwner(UUID owner) {
    setLocal("app.user_id", owner.toString());
  }

  private void setScope(String scope) {
    setLocal("app.scope", scope);
  }

  private void setLocal(String name, String value) {
    var mapped =
        jdbc.sql("SELECT set_config(:name, :value, true)")
            .param("name", name)
            .param("value", value)
            .query(String.class);
    if (mapped != null) {
      mapped.single();
    }
  }
}
