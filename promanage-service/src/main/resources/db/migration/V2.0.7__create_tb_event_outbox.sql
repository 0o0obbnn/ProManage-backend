-- V2.0.7 — tb_event_outbox（ADR0005 事件 outbox）
-- 领域事件与业务同事务写入此表，独立投递器异步分发。
CREATE SEQUENCE IF NOT EXISTS tb_event_outbox_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_event_outbox (
    id              bigint DEFAULT nextval('tb_event_outbox_id_seq') NOT NULL PRIMARY KEY,
    event_id        varchar(64)  NOT NULL,          -- 全局唯一事件ID（UUID）
    aggregate_type  varchar(64)  NOT NULL,          -- 聚合类型 如 ChangeRequest
    aggregate_id    bigint       NOT NULL,
    event_type      varchar(128) NOT NULL,          -- 如 change.approved
    payload         text         NOT NULL,          -- JSON
    status          integer      DEFAULT 0 NOT NULL,-- 0待投递 1已投递 2失败
    retry_count     integer      DEFAULT 0 NOT NULL,
    next_retry_at   timestamp,
    organization_id bigint       DEFAULT 1,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE UNIQUE INDEX uk_outbox_event_id ON tb_event_outbox(event_id);
CREATE INDEX idx_outbox_status ON tb_event_outbox(status, next_retry_at);
