-- Walking skeleton schema (unit u1-walking-skeleton). Each table has one owner (contract C12).
-- app_user: credential store. U2 writes accounts through U1's user store (BR1.1, FR1.3).
CREATE TABLE app_user (
    user_id       UUID PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('TRAVELLER', 'ADMINISTRATOR')),
    created_at    TIMESTAMPTZ  NOT NULL
);

-- token_revocation: a token ended by sign-out, kept until it would have expired anyway (A-6, BR1.7).
CREATE TABLE token_revocation (
    token_id   VARCHAR(64) PRIMARY KEY,
    revoked_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);

-- Supports the daily purge that removes rows past expiry (R1.4, BR1.8).
CREATE INDEX token_revocation_expires_at_idx ON token_revocation (expires_at);

-- conversation: one chat conversation of a user (Q5 A). Owner is U1 for the skeleton, U3 from B5.
CREATE TABLE conversation (
    conversation_id UUID PRIMARY KEY,
    owner_user_id   UUID        NOT NULL REFERENCES app_user (user_id),
    created_at      TIMESTAMPTZ NOT NULL
);

-- Supports the owner check on every conversation request (BR6.3).
CREATE INDEX conversation_owner_user_id_idx ON conversation (owner_user_id);

-- conversation_message: the message list of a conversation, one row per message (Q5 A).
-- message_seq keeps the order the messages were written in.
CREATE TABLE conversation_message (
    message_seq     BIGSERIAL PRIMARY KEY,
    conversation_id UUID        NOT NULL REFERENCES conversation (conversation_id) ON DELETE CASCADE,
    role            VARCHAR(16) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    text            TEXT        NOT NULL,
    sent_at         TIMESTAMPTZ NOT NULL
);

-- Reads a conversation's messages in order.
CREATE INDEX conversation_message_conversation_idx ON conversation_message (conversation_id, message_seq);
