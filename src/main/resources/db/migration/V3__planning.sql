-- Planning (unit u3-planning, owner U3, Bolt B5). Adds the plan table, extends the conversation
-- tables that U1 created (no column is renamed), and turns on row-level security for every table
-- that holds a traveller's plans or conversations (NFR15, BR3.x).
--
-- Row-level security: the application sets app.user_id to the signed-in user at the start of each
-- transaction (set_config(..., true)). A row is visible only to that user. Two narrow scopes exist
-- and are set by the application only inside its own transactions: 'owner-check' (reads the owner
-- of one id so a refusal can say 403 instead of 404) and 'purge' (the daily retention job, BR7.x).
-- The table owner is subject to these policies too (FORCE ROW LEVEL SECURITY).

-- plan: one saved plan of one user (FR2.4). content holds the sections and the narrative as JSON.
CREATE TABLE plan (
    plan_id              UUID PRIMARY KEY,
    owner_user_id        UUID         NOT NULL REFERENCES app_user (user_id),
    destination          VARCHAR(120) NOT NULL,
    start_date           DATE         NOT NULL,
    end_date             DATE         NOT NULL CHECK (end_date >= start_date),
    constraints          VARCHAR(500),
    minimum_hotel_rating SMALLINT     NOT NULL CHECK (minimum_hotel_rating BETWEEN 1 AND 5),
    status               VARCHAR(16)  NOT NULL CHECK (status IN ('draft', 'planned', 'cancelled')),
    created_at           TIMESTAMPTZ  NOT NULL,
    content              JSONB        NOT NULL
);

-- Newest-first page of one owner's plans (BR3.x paging); the order keys match the cursor.
CREATE INDEX plan_owner_created_idx ON plan (owner_user_id, created_at DESC, plan_id DESC);

-- Supports the daily retention delete (AC7.1.1).
CREATE INDEX plan_created_at_idx ON plan (created_at);

-- Extension of U1's conversation_message: the plan an assistant reply produced, if any.
ALTER TABLE conversation_message
    ADD COLUMN plan_id UUID REFERENCES plan (plan_id) ON DELETE SET NULL;

-- Newest-first page of one owner's conversations, matching the cursor order.
CREATE INDEX conversation_owner_created_idx
    ON conversation (owner_user_id, created_at DESC, conversation_id DESC);

-- Supports the daily retention delete (AC7.1.1).
CREATE INDEX conversation_created_at_idx ON conversation (created_at);

-- Row-level security (NFR15). The owner policy names the signed-in user from the transaction.
ALTER TABLE plan ENABLE ROW LEVEL SECURITY;
ALTER TABLE plan FORCE ROW LEVEL SECURITY;
CREATE POLICY plan_owner_only ON plan
    USING (owner_user_id = NULLIF(current_setting('app.user_id', true), '')::uuid
           OR current_setting('app.scope', true) IN ('owner-check', 'purge'))
    WITH CHECK (owner_user_id = NULLIF(current_setting('app.user_id', true), '')::uuid);

ALTER TABLE conversation ENABLE ROW LEVEL SECURITY;
ALTER TABLE conversation FORCE ROW LEVEL SECURITY;
CREATE POLICY conversation_owner_only ON conversation
    USING (owner_user_id = NULLIF(current_setting('app.user_id', true), '')::uuid
           OR current_setting('app.scope', true) IN ('owner-check', 'purge'))
    WITH CHECK (owner_user_id = NULLIF(current_setting('app.user_id', true), '')::uuid);

-- A message is visible when its conversation is. Messages carry no owner column of their own.
ALTER TABLE conversation_message ENABLE ROW LEVEL SECURITY;
ALTER TABLE conversation_message FORCE ROW LEVEL SECURITY;
CREATE POLICY conversation_message_owner_only ON conversation_message
    USING (EXISTS (SELECT 1 FROM conversation c
                   WHERE c.conversation_id = conversation_message.conversation_id))
    WITH CHECK (EXISTS (SELECT 1 FROM conversation c
                        WHERE c.conversation_id = conversation_message.conversation_id));
