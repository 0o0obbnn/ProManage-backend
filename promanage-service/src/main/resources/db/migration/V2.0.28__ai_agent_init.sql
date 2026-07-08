-- V2.0.28__ai_agent_init.sql

CREATE TABLE tb_ai_thread_metadata (
    thread_id       VARCHAR(64)     NOT NULL,
    job_id          VARCHAR(64)     NOT NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'RUNNING',
    revision_count  INTEGER         NOT NULL DEFAULT 0,
    tokens_used     INTEGER         NOT NULL DEFAULT 0,
    latency_ms      INTEGER         NOT NULL DEFAULT 0,
    model_used      VARCHAR(64),
    organization_id BIGINT          NOT NULL,
    expires_at      TIMESTAMPTZ     NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_ai_thread_metadata PRIMARY KEY (thread_id)
);

CREATE INDEX idx_thread_meta_org_status ON tb_ai_thread_metadata(organization_id, status);
CREATE INDEX idx_thread_meta_expires ON tb_ai_thread_metadata(expires_at);

CREATE TABLE tb_ai_feedback (
    id                  BIGINT          NOT NULL GENERATED ALWAYS AS IDENTITY,
    thread_id           VARCHAR(64)     NOT NULL,
    organization_id     BIGINT          NOT NULL,
    job_id              VARCHAR(64)     NOT NULL,
    test_case_id        BIGINT,
    feature_draft_id    VARCHAR(64),
    action              VARCHAR(16)     NOT NULL,
    reviewer_id         BIGINT          NOT NULL,
    comment             TEXT,
    rework_instructions TEXT,
    rejection_reasons   TEXT,
    original_draft      TEXT,
    revised_draft       TEXT,
    confidence_score    NUMERIC(3,2),
    quality_rating      INTEGER,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    creator_id          BIGINT,
    updater_id          BIGINT,
    version             INTEGER         NOT NULL DEFAULT 0,
    deleted             SMALLINT        NOT NULL DEFAULT 0,
    deleted_by          BIGINT,
    CONSTRAINT pk_ai_feedback PRIMARY KEY (id)
);

CREATE INDEX idx_feedback_thread ON tb_ai_feedback(thread_id);
CREATE INDEX idx_feedback_job ON tb_ai_feedback(job_id);
CREATE INDEX idx_feedback_reviewer ON tb_ai_feedback(reviewer_id);
CREATE INDEX idx_feedback_org ON tb_ai_feedback(organization_id);

CREATE TABLE tb_llm_call_log (
    id                  BIGINT          NOT NULL GENERATED ALWAYS AS IDENTITY,
    thread_id           VARCHAR(64)     NOT NULL,
    organization_id     BIGINT          NOT NULL,
    job_id              VARCHAR(64)     NOT NULL,
    node_name           VARCHAR(64)     NOT NULL,
    provider            VARCHAR(32)     NOT NULL,
    model               VARCHAR(64)     NOT NULL,
    prompt_hash         VARCHAR(64),
    prompt_tokens       INTEGER         NOT NULL DEFAULT 0,
    completion_tokens   INTEGER         NOT NULL DEFAULT 0,
    total_tokens        INTEGER         NOT NULL DEFAULT 0,
    cost_usd            NUMERIC(10,6)   NOT NULL DEFAULT 0,
    latency_ms          INTEGER         NOT NULL DEFAULT 0,
    status              VARCHAR(16)     NOT NULL,
    cache_hit           BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_llm_call_log PRIMARY KEY (id)
);

CREATE INDEX idx_llm_log_org_period ON tb_llm_call_log(created_at);
CREATE INDEX idx_llm_log_job ON tb_llm_call_log(job_id);
CREATE INDEX idx_llm_log_status ON tb_llm_call_log(status);

CREATE TABLE tb_llm_quota (
    id                      BIGINT          NOT NULL GENERATED ALWAYS AS IDENTITY,
    organization_id         BIGINT          NOT NULL,
    quota_month             VARCHAR(7)      NOT NULL,
    monthly_token_limit     BIGINT          NOT NULL DEFAULT 1000000,
    used_tokens             BIGINT          NOT NULL DEFAULT 0,
    monthly_call_limit      INTEGER         NOT NULL DEFAULT 5000,
    used_calls              INTEGER         NOT NULL DEFAULT 0,
    warning_threshold       NUMERIC(3,2)    NOT NULL DEFAULT 0.80,
    status                  VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE',
    last_reset_at           TIMESTAMPTZ,
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    creator_id              BIGINT,
    updater_id              BIGINT,
    version                 INTEGER         NOT NULL DEFAULT 0,
    deleted                 SMALLINT        NOT NULL DEFAULT 0,
    deleted_by              BIGINT,
    CONSTRAINT pk_llm_quota PRIMARY KEY (id),
    CONSTRAINT uq_llm_quota_org_month UNIQUE (organization_id, quota_month)
);

CREATE INDEX idx_quota_status ON tb_llm_quota(status);

INSERT INTO tb_permission (permission_code, permission_name, type, parent_id, is_system, display_order)
SELECT 'ai:generate', 'AI测试生成-触发', 'API', NULL, false, 0
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'ai:generate');

INSERT INTO tb_permission (permission_code, permission_name, type, parent_id, is_system, display_order)
SELECT 'ai:review', 'AI测试生成-审批', 'API', NULL, false, 0
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'ai:review');

INSERT INTO tb_permission (permission_code, permission_name, type, parent_id, is_system, display_order)
SELECT 'ai:view-log', 'AI测试生成-查看日志', 'API', NULL, false, 0
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'ai:view-log');

INSERT INTO tb_permission (permission_code, permission_name, type, parent_id, is_system, display_order)
SELECT 'ai:manage-quota', 'AI测试生成-配额管理', 'API', NULL, false, 0
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'ai:manage-quota');
