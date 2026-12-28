package com.travelassistant.knowledge;

import java.util.List;
import java.util.Optional;

/**
 * The vector index the knowledge base writes to and searches (FR3.2, C11). Qdrant is the one
 * adapter ({@link QdrantVectorStore}); the services depend on this interface, so their tests need
 * no Qdrant. Every failure is a {@link VectorStoreException}.
 */
public interface KnowledgeVectorStore {

  /**
   * Returns the dimension a collection was created with.
   *
   * @param collection the collection name
   * @return the dimension, or empty when the collection does not exist
   * @throws VectorStoreException when the index cannot be reached
   */
  Optional<Integer> storedDimension(String collection);

  /**
   * Creates a collection with cosine distance and a keyword index on the document id.
   *
   * @param collection the collection name
   * @param dimensions the vector size
   * @throws VectorStoreException when the index cannot be reached or refuses the request
   */
  void createCollection(String collection, int dimensions);

  /**
   * Writes chunk vectors. A point id is new for every chunk.
   *
   * @param collection the collection name
   * @param chunks the chunks with their vectors
   * @throws VectorStoreException when the write fails
   */
  void upsert(String collection, List<ChunkVector> chunks);

  /**
   * Returns the nearest chunks to a query vector, highest score first.
   *
   * @param collection the collection name
   * @param query the query vector
   * @param limit the most chunks to return
   * @return the hits in score order
   * @throws VectorStoreException when the search fails
   */
  List<VectorHit> search(String collection, float[] query, int limit);

  /**
   * Removes every chunk of a document, of any revision.
   *
   * @param collection the collection name
   * @param documentId the document id
   * @throws VectorStoreException when the delete fails
   */
  void deleteDocument(String collection, String documentId);

  /**
   * Removes the chunks of a document that are not of the kept revision (BR4.12).
   *
   * @param collection the collection name
   * @param documentId the document id
   * @param keptRevisionId the revision to keep
   * @throws VectorStoreException when the delete fails
   */
  void deleteOtherRevisions(String collection, String documentId, String keptRevisionId);

  /**
   * Removes only the chunks of one specific revision (compensation for a failed replace, which must
   * never delete another revision's live vectors).
   *
   * @param collection the collection name
   * @param documentId the document id
   * @param revisionId the staged revision to remove
   * @throws VectorStoreException when the delete fails
   */
  void deleteRevision(String collection, String documentId, String revisionId);

  /**
   * One chunk to write.
   *
   * @param documentId the document it belongs to
   * @param revisionId the revision it was written in
   * @param chunkIndex its position in the document
   * @param text the chunk text, kept only for retrieval and the excerpt (BR4.10)
   * @param vector the embedding
   */
  record ChunkVector(
      String documentId, String revisionId, int chunkIndex, String text, float[] vector) {}

  /**
   * One match from a search.
   *
   * @param documentId the document of the chunk
   * @param revisionId the revision of the chunk
   * @param text the chunk text
   * @param score the similarity score, highest first
   */
  record VectorHit(String documentId, String revisionId, String text, float score) {}
}
