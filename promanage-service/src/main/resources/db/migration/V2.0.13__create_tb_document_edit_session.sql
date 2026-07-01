-- V2.0.13 — tb_document_edit_session（P0-1 文档域，协同编辑）
-- 协同编辑会话，心跳维持在线状态，用于冲突检测与协同光标。
CREATE SEQUENCE IF NOT EXISTS tb_document_edit_session_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_document_edit_session (
    id              bigint DEFAULT nextval('tb_document_edit_session_id_seq') NOT NULL PRIMARY KEY,
    document_id     bigint       NOT NULL,
    user_id         bigint       NOT NULL,
    session_token   varchar(64)  NOT NULL,
    status          integer      DEFAULT 1 NOT NULL,-- 1活跃 0结束
    last_heartbeat  timestamp,
    organization_id bigint DEFAULT 1,
    creator_id      bigint,
    updater_id      bigint,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version         bigint DEFAULT 1 NOT NULL,
    deleted         boolean DEFAULT false NOT NULL,
    deleted_by      bigint
);

CREATE INDEX idx_doc_edit_doc ON tb_document_edit_session(document_id, status);
