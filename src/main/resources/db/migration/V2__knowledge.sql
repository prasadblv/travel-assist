-- Knowledge catalogue (unit u4-knowledge, owner U4). One row per administrator-loaded document (FR3.1,
-- FR3.4). The original file is not kept, and the chunk text lives only in the Qdrant payload
-- (FR3.2). revision_id names the vectors that are current for the document (BR4.10, BR4.11).
CREATE TABLE knowledge_document (
    document_id       UUID PRIMARY KEY,
    title             VARCHAR(200) NOT NULL,
    author            VARCHAR(200),
    source_type       VARCHAR(64),
    loaded_by_user_id UUID         NOT NULL REFERENCES app_user (user_id),
    loaded_at         TIMESTAMPTZ  NOT NULL,
    revision_id       UUID         NOT NULL,
    chunk_count       INTEGER      NOT NULL CHECK (chunk_count >= 1),
    collection_name   VARCHAR(200) NOT NULL
);

-- Supports the newest-first page of the document list (BR4.14).
CREATE INDEX knowledge_document_loaded_at_idx ON knowledge_document (loaded_at DESC, document_id DESC);
