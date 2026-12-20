-- V2.0.9 — tb_job（ADR0006 异步作业）
-- 作业状态机：0PENDING → 1RUNNING → 2SUCCEEDED | 3FAILED | 4CANCELLED
CREATE SEQUENCE IF NOT EXISTS tb_job_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_job (
    id              bigint DEFAULT nextval('tb_job_id_seq') NOT NULL PRIMARY KEY,
    job_id          varchar(64)  NOT NULL,          -- 对外 UUID
    type            varchar(64)  NOT NULL,          -- 作业类型
    status          integer      DEFAULT 0 NOT NULL,-- 0PENDING 1RUNNING 2SUCCEEDED 3FAILED 4CANCELLED
    payload         text,                           -- JSON 入参
    progress        numeric(5,4) DEFAULT 0,         -- 0~1
    result_ref      text,                           -- 结果引用（MinIO key 或 JSON）
    error           text,
    idempotency_key varchar(128),                   -- 幂等键（ADR0004）
    callback_url    varchar(512),
    submitter_id    bigint,
    organization_id bigint DEFAULT 1,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    started_at      timestamp,
    finished_at     timestamp
);

CREATE UNIQUE INDEX uk_job_job_id ON tb_job(job_id);
CREATE INDEX idx_job_status ON tb_job(status);
-- 幂等唯一索引：(submitter_id, type, idempotency_key) 组合唯一。
-- 注：DDL 规格用 partial index (WHERE idempotency_key IS NOT NULL)，此处改为普通
-- 唯一索引以兼容 H2；多列唯一约束中 NULL 值不冲突，语义等价（无幂等键的记录互不干扰）。
CREATE UNIQUE INDEX uk_job_idem ON tb_job(submitter_id, type, idempotency_key);
