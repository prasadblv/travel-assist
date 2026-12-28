package com.travelassistant.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.travelassistant.shared.PagePosition;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The conversation store over {@code conversation} and {@code conversation_message}, with the JDBC
 * client mocked at the store boundary. Real SQL and the message order are covered by the
 * integration tests against PostgreSQL.
 */
class JdbcConversationStoreTest {

  private static final UUID CONVERSATION_ID =
      UUID.fromString("00000000-0000-0000-0000-0000000000c1");
  private static final UUID OWNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
  private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

  private JdbcClient jdbc;
  private JdbcClient.StatementSpec statement;
  private JdbcConversationStore store;

  @BeforeEach
  void setUp() {
    jdbc = mock(JdbcClient.class);
    statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
    when(jdbc.sql(anyString())).thenReturn(statement);
    store = new JdbcConversationStore(jdbc);
  }

  @Test
  void findMapsTheRowToAConversation() throws Exception {
    JdbcClient.MappedQuerySpec<Conversation> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.optional())
        .thenReturn(Optional.of(new Conversation(CONVERSATION_ID, OWNER_ID, NOW)));
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.find(CONVERSATION_ID, OWNER_ID, NOW)).isPresent();
    verify(statement).param("conversationId", CONVERSATION_ID);

    Conversation mappedRow = conversationMapper().mapRow(conversationRow(), 0);
    assertThat(mappedRow).isEqualTo(new Conversation(CONVERSATION_ID, OWNER_ID, NOW));
  }

  @Test
  void findReturnsEmptyForAnUnknownConversation() {
    JdbcClient.MappedQuerySpec<Conversation> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.optional()).thenReturn(Optional.empty());
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.find(CONVERSATION_ID, OWNER_ID, NOW)).isEmpty();
  }

  @Test
  void createInsertsTheOwnerAndTheTimeAndReturnsTheConversation() {
    Conversation created = store.create(OWNER_ID, NOW);

    verify(statement).param("ownerUserId", OWNER_ID);
    verify(statement).param("createdAt", Timestamp.from(NOW));
    verify(statement).update();
    assertThat(created.ownerUserId()).isEqualTo(OWNER_ID);
    assertThat(created.conversationId()).isNotNull();
  }

  @Test
  void appendMessageStoresTheRoleTextAndTime() {
    store.appendMessage(OWNER_ID, CONVERSATION_ID, MessageRole.USER, "Hello", NOW, null);

    verify(statement).param("role", MessageRole.USER.name());
    verify(statement).param("text", "Hello");
    verify(statement).param("sentAt", Timestamp.from(NOW));
    verify(statement).update();
  }

  @Test
  void ownerOfUsesTheOwnerCheckScopeAndReturnsTheOwner() {
    JdbcClient.MappedQuerySpec<UUID> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.optional()).thenReturn(Optional.of(OWNER_ID));
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.ownerOf(CONVERSATION_ID, NOW)).contains(OWNER_ID);
  }

  @Test
  void findWithOwnerCheckMapsAnExistingConversation() {
    JdbcClient.MappedQuerySpec<Conversation> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.optional())
        .thenReturn(Optional.of(new Conversation(CONVERSATION_ID, OWNER_ID, NOW)));
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.find(CONVERSATION_ID))
        .contains(new Conversation(CONVERSATION_ID, OWNER_ID, NOW));
  }

  @Test
  void appendMessageByConversationResolvesTheOwner() {
    JdbcClient.MappedQuerySpec<UUID> ownerQuery = mock(JdbcClient.MappedQuerySpec.class);
    when(ownerQuery.optional()).thenReturn(Optional.of(OWNER_ID));
    doReturn(ownerQuery).when(statement).query(any(RowMapper.class));

    store.appendMessage(CONVERSATION_ID, MessageRole.USER, "Hello", NOW);

    verify(statement, atLeastOnce()).param("conversationId", CONVERSATION_ID);
    verify(statement).param("value", OWNER_ID.toString());
  }

  @Test
  void appendMessageByConversationRejectsAMissingConversation() {
    JdbcClient.MappedQuerySpec<UUID> ownerQuery = mock(JdbcClient.MappedQuerySpec.class);
    when(ownerQuery.optional()).thenReturn(Optional.empty());
    doReturn(ownerQuery).when(statement).query(any(RowMapper.class));

    assertThatThrownBy(() -> store.appendMessage(CONVERSATION_ID, MessageRole.USER, "Hello", NOW))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Conversation not found");
  }

  @Test
  void recentMessagesReturnsOldestFirst() {
    JdbcClient.MappedQuerySpec<ChatMessage> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.list())
        .thenReturn(
            List.of(
                new ChatMessage(MessageRole.ASSISTANT, "Second", NOW),
                new ChatMessage(MessageRole.USER, "First", NOW.minusSeconds(1))));
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.recentMessages(OWNER_ID, CONVERSATION_ID, 2))
        .extracting(ChatMessage::text)
        .containsExactly("First", "Second");
  }

  @Test
  void pagesConversationsWithAndWithoutAPosition() {
    JdbcClient.MappedQuerySpec<ConversationSummary> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.list()).thenReturn(List.of());
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.page(OWNER_ID, NOW, null, 10)).isEmpty();

    PagePosition after = new PagePosition(NOW, CONVERSATION_ID);
    assertThat(store.page(OWNER_ID, NOW, after, 10)).isEmpty();
    verify(statement).param("afterCreatedAt", Timestamp.from(NOW));
    verify(statement).param("afterId", CONVERSATION_ID);
  }

  @Test
  void purgeDeletesExpiredConversations() {
    store.purgeCreatedBefore(NOW);

    verify(statement).param("cutoff", Timestamp.from(NOW));
    verify(statement).update();
  }

  @Test
  void chatMessageValueObjectCoversTextEqualsAndHashCode() {
    ChatMessage first = new ChatMessage(MessageRole.USER, "Hello", NOW);
    ChatMessage same = new ChatMessage(MessageRole.USER, "Hello", NOW);
    ChatMessage different = new ChatMessage(MessageRole.ASSISTANT, "Bye", NOW);

    assertThat(first).isEqualTo(same).isNotEqualTo(different).isNotEqualTo(null);
    assertThat(first.hashCode()).isEqualTo(same.hashCode());
    assertThat(first.toString()).contains("role=USER", "text=Hello");
  }

  @Test
  void messagesMapsEachRowToAChatMessage() throws Exception {
    JdbcClient.MappedQuerySpec<ChatMessage> mapped = mock(JdbcClient.MappedQuerySpec.class);
    when(mapped.list()).thenReturn(List.of(new ChatMessage(MessageRole.USER, "Hi", NOW)));
    doReturn(mapped).when(statement).query(any(RowMapper.class));

    assertThat(store.messages(OWNER_ID, CONVERSATION_ID)).hasSize(1);
    verify(statement).param("conversationId", CONVERSATION_ID);

    ResultSet row = mock(ResultSet.class);
    when(row.getString("role")).thenReturn("ASSISTANT");
    when(row.getString("text"))
        .thenReturn("I've saved your trip plan with owner checks and conversation history.");
    when(row.getTimestamp("sent_at")).thenReturn(Timestamp.from(NOW));
    ChatMessage reply = messageMapper().mapRow(row, 0);
    assertThat(reply.role()).isEqualTo(MessageRole.ASSISTANT);
    assertThat(reply.text())
        .isEqualTo("I've saved your trip plan with owner checks and conversation history.");
  }

  @SuppressWarnings("unchecked")
  private RowMapper<Conversation> conversationMapper() {
    ArgumentCaptor<RowMapper<Conversation>> captor = ArgumentCaptor.forClass(RowMapper.class);
    verify(statement).query(captor.capture());
    return captor.getValue();
  }

  @SuppressWarnings("unchecked")
  private RowMapper<ChatMessage> messageMapper() {
    ArgumentCaptor<RowMapper<ChatMessage>> captor = ArgumentCaptor.forClass(RowMapper.class);
    verify(statement).query(captor.capture());
    return captor.getValue();
  }

  private static ResultSet conversationRow() throws Exception {
    ResultSet row = mock(ResultSet.class);
    when(row.getObject("conversation_id", UUID.class)).thenReturn(CONVERSATION_ID);
    when(row.getObject("owner_user_id", UUID.class)).thenReturn(OWNER_ID);
    when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(NOW));
    return row;
  }
}
