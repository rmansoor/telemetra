--
-- SPDX-FileCopyrightText: Copyright Telemetra
-- SPDX-License-Identifier: Apache-2.0
--

-- Change plans (A0-S1), docs/specs/a0-change-plans.md "Storage". Owned by the changeplan module; no platform table
-- is changed. Times are epoch milliseconds, like the platform's own tables.

CREATE TABLE IF NOT EXISTS telemetra_change_plan (
    id                uuid         NOT NULL PRIMARY KEY,
    tenant_id         uuid         NOT NULL,
    customer_id       uuid,
    title             varchar(255) NOT NULL,
    summary           varchar(4096),
    origin            varchar(16)  NOT NULL,
    client_name       varchar(255),
    client_version    varchar(64),
    agent_key_id      uuid,
    ai_model_id       varchar(255),
    conversation_id   varchar(255),
    source_ref        jsonb,
    proposed_by       uuid         NOT NULL,
    state             varchar(16)  NOT NULL,
    plan_hash         varchar(64),
    risk              varchar(8),
    approval_required boolean      NOT NULL DEFAULT false,
    changes_made      varchar(8),
    applied_by        uuid,
    applied_at        bigint,
    rollback_of       uuid,
    rolled_back_by    uuid,
    created_time      bigint       NOT NULL,
    updated_time      bigint       NOT NULL,
    submitted_time    bigint,
    version           bigint       NOT NULL,
    CONSTRAINT telemetra_change_plan_hash_when_submitted CHECK (state = 'DRAFT' OR plan_hash IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS idx_telemetra_change_plan_tenant_state
    ON telemetra_change_plan (tenant_id, state, created_time DESC);
CREATE INDEX IF NOT EXISTS idx_telemetra_change_plan_tenant_proposer
    ON telemetra_change_plan (tenant_id, proposed_by, created_time DESC);

CREATE TABLE IF NOT EXISTS telemetra_change_plan_op (
    plan_id      uuid        NOT NULL REFERENCES telemetra_change_plan (id) ON DELETE CASCADE,
    seq          int         NOT NULL,
    ref          varchar(64),
    action       varchar(8)  NOT NULL,
    entity_type  varchar(32) NOT NULL,
    entity_id    uuid,
    expected     jsonb,
    desired      jsonb,
    ref_bindings jsonb,
    patch        jsonb,
    before       jsonb,
    result       jsonb,
    PRIMARY KEY (plan_id, seq)
);

CREATE TABLE IF NOT EXISTS telemetra_change_plan_event (
    seq                bigserial   NOT NULL PRIMARY KEY,
    plan_id            uuid        NOT NULL REFERENCES telemetra_change_plan (id) ON DELETE CASCADE,
    tenant_id          uuid        NOT NULL,
    type               varchar(32) NOT NULL,
    created_time       bigint      NOT NULL,
    actor_user_id      uuid,
    actor_agent_key_id uuid,
    details            jsonb
);

CREATE INDEX IF NOT EXISTS idx_telemetra_change_plan_event_plan
    ON telemetra_change_plan_event (plan_id, seq);

-- The history is append-only: rows may be removed with their plan (retention, A0-S12) but never changed.
CREATE OR REPLACE FUNCTION telemetra_change_plan_event_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'telemetra_change_plan_event is append-only';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS telemetra_change_plan_event_no_update ON telemetra_change_plan_event;
CREATE TRIGGER telemetra_change_plan_event_no_update
    BEFORE UPDATE ON telemetra_change_plan_event
    FOR EACH ROW EXECUTE FUNCTION telemetra_change_plan_event_immutable();
