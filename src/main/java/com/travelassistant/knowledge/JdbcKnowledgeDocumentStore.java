package com.travelassistant.knowledge;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL implementation of {@link KnowledgeDocumentStore} over {@code knowledge_document}. */
@Repository
public class JdbcKnowledgeDocumentStore implements KnowledgeDocumentStore {

  private static final String SELECT_COLUMNS =
      "SELECT document_id, title, author, source_type, loaded_by_user_id, loaded_at, revision_id,"
          + " chunk_count, collection_name FROM knowledge_document ";

  private static final RowMapper<KnowledgeDocument> DOCUMENT_ROW =
      (rs, rowNum) ->
          new KnowledgeDocument(
              rs.getObject("document_id", UUID.class),
              rs.getString("title"),
              rs.getString("author"),
              rs.getString("source_type"),
              rs.getObject("loaded_by_user_id", UUID.class),
              rs.getTimestamp("loaded_at").toInstant(),
              rs.getObject("revision_id", UUID.class),
              rs.getInt("chunk_count"),
              rs.getString("collection_name"));

  private final JdbcClient jdbc;

  /**
   * Creates the store.
   *
   * @param jdbc the application database client
   */
  public JdbcKnowledgeDocumentStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void insert(KnowledgeDocument document) {
    jdbc.sql(
            "INSERT INTO knowledge_document (document_id, title, author, source_type,"
                + " loaded_by_user_id, loaded_at, revision_id, chunk_count, collection_name)"
                + " VALUES (:documentId, :title, :author, :sourceType, :loadedBy, :loadedAt,"
                + " :revisionId, :chunkCount, :collectionName)")
        .param("documentId", document.documentId())
        .param("title", document.title())
        .param("author", document.author())
        .param("sourceType", document.sourceType())
        .param("loadedBy", document.loadedByUserId())
        .param("loadedAt", Timestamp.from(document.loadedAt()))
        .param("revisionId", document.revisionId())
        .param("chunkCount", document.chunkCount())
        .param("collectionName", document.collectionName())
        .update();
  }

  @Override
  public Optional<KnowledgeDocument> lockById(UUID documentId) {
    return jdbc.sql(SELECT_COLUMNS + "WHERE document_id = :documentId FOR UPDATE")
        .param("documentId", documentId)
        .query(DOCUMENT_ROW)
        .optional();
  }

  @Override
  public void updateRevision(KnowledgeDocument document) {
    jdbc.sql(
            "UPDATE knowledge_document SET title = :title, author = :author,"
                + " source_type = :sourceType, loaded_by_user_id = :loadedBy, loaded_at = :loadedAt,"
                + " revision_id = :revisionId, chunk_count = :chunkCount"
                + " WHERE document_id = :documentId")
        .param("title", document.title())
        .param("author", document.author())
        .param("sourceType", document.sourceType())
        .param("loadedBy", document.loadedByUserId())
        .param("loadedAt", Timestamp.from(document.loadedAt()))
        .param("revisionId", document.revisionId())
        .param("chunkCount", document.chunkCount())
        .param("documentId", document.documentId())
        .update();
  }

  @Override
  public void delete(UUID documentId) {
    jdbc.sql("DELETE FROM knowledge_document WHERE document_id = :documentId")
        .param("documentId", documentId)
        .update();
  }

  @Override
  public List<KnowledgeDocument> page(DocumentPosition after, int limit) {
    if (after == null) {
      return jdbc.sql(SELECT_COLUMNS + "ORDER BY loaded_at DESC, document_id DESC LIMIT :limit")
          .param("limit", limit + 1)
          .query(DOCUMENT_ROW)
          .list();
    }
    return jdbc.sql(
            SELECT_COLUMNS
                + "WHERE (loaded_at, document_id) < (:loadedAt, :documentId)"
                + " ORDER BY loaded_at DESC, document_id DESC LIMIT :limit")
        .param("loadedAt", Timestamp.from(after.loadedAt()))
        .param("documentId", after.documentId())
        .param("limit", limit + 1)
        .query(DOCUMENT_ROW)
        .list();
  }

  @Override
  public Map<String, DocumentHead> currentHeads(Collection<String> documentIds) {
    Map<String, DocumentHead> heads = new HashMap<>();
    if (documentIds.isEmpty()) {
      return heads;
    }
    List<UUID> ids = new ArrayList<>(documentIds.size());
    for (String id : documentIds) {
      ids.add(UUID.fromString(id));
    }
    jdbc.sql(
            "SELECT document_id, title, revision_id FROM knowledge_document WHERE document_id IN (:ids)")
        .param("ids", ids)
        .query(
            (rs, rowNum) -> {
              heads.put(
                  rs.getObject("document_id", UUID.class).toString(),
                  new DocumentHead(
                      rs.getString("title"), rs.getObject("revision_id", UUID.class).toString()));
              return null;
            })
        .list();
    return heads;
  }
}
