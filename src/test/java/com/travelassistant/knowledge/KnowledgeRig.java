package com.travelassistant.knowledge;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.travelassistant.embedding.EmbeddingClientFactory;
import com.travelassistant.identity.AdministratorCheck;
import com.travelassistant.identity.Caller;
import com.travelassistant.identity.Role;
import com.travelassistant.knowledge.KnowledgeFakes.FakeEmbeddingClient;
import com.travelassistant.knowledge.KnowledgeFakes.InMemoryDocumentStore;
import com.travelassistant.knowledge.KnowledgeFakes.InMemoryVectorStore;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Wires the real knowledge services over the in-memory fakes, so each test starts from the same
 * state and reads the same counters. The chunk size is small (40 characters) so a short text makes
 * several chunks.
 */
final class KnowledgeRig {

  static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
  static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  static final UUID TRAVELLER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
  static final KnowledgeCollection COLLECTION =
      new KnowledgeCollection("knowledge_test", FakeEmbeddingClient.DIMENSIONS);

  final FakeEmbeddingClient embedding = new FakeEmbeddingClient();
  final InMemoryVectorStore vectors = new InMemoryVectorStore();
  final InMemoryDocumentStore store = new InMemoryDocumentStore();
  final SimpleMeterRegistry registry = new SimpleMeterRegistry();
  final KnowledgeMetrics metrics = new KnowledgeMetrics(registry);
  final KnowledgeProperties properties;
  final DocumentService documents;
  final KnowledgeRetrievalService retrieval;

  KnowledgeRig() {
    this(defaultProperties(5, 300));
  }

  KnowledgeRig(KnowledgeProperties properties) {
    this.properties = properties;
    EmbeddingClientFactory factory = mock(EmbeddingClientFactory.class);
    when(factory.client()).thenReturn(embedding);
    KnowledgeEmbedder embedder = new KnowledgeEmbedder(factory, metrics);
    this.documents =
        new DocumentService(
            store,
            vectors,
            embedder,
            COLLECTION,
            properties,
            new AdministratorCheck(),
            new TransactionTemplate(mock(PlatformTransactionManager.class)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    this.retrieval =
        new KnowledgeRetrievalService(
            vectors, store, embedder, COLLECTION, properties, metrics, new AdministratorCheck());
  }

  static KnowledgeProperties defaultProperties(int planTopK, int excerpt) {
    return new KnowledgeProperties(
        "knowledge_test",
        false,
        new KnowledgeProperties.Qdrant("http://unused.test", "", Duration.ofSeconds(1)),
        40,
        10,
        1_048_576L,
        5,
        20,
        planTopK,
        excerpt);
  }

  static Caller administrator() {
    return new Caller(ADMIN_ID, Role.ADMINISTRATOR, "admin-token", NOW.plusSeconds(3600));
  }

  static Caller traveller() {
    return new Caller(TRAVELLER_ID, Role.TRAVELLER, "traveller-token", NOW.plusSeconds(3600));
  }

  static MockMultipartFile text(String name, String content) {
    return new MockMultipartFile(
        "file", name, "text/plain", content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  /** Loads a document as an administrator and returns its summary. */
  DocumentSummary load(String title, String content) {
    return documents.load(administrator(), text(title + ".txt", content), title, null, null);
  }
}
