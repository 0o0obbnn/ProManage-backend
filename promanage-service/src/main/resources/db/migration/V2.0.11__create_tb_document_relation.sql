-- V2.0.11 — tb_document_relation（P0-1 文档域）
-- 文档关联关系（文档↔文档/任务/变更/测试用例）。
CREATE SEQUENCE IF NOT EXISTS tb_document_relation_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_document_relation (
    id              bigint DEFAULT nextval('tb_document_relation_id_seq') NOT NULL PRIMARY KEY,
    source_doc_id   bigint       NOT NULL,
    target_type     varchar(32)  NOT NULL,          -- DOCUMENT/TASK/CHANGE/TEST_CASE
    target_id       bigint       NOT NULL,
    relation_type   varchar(32)  NOT NULL,          -- REFERENCES/DERIVED_FROM/RELATED
    organization_id bigint DEFAULT 1,
    creator_id      bigint,
    updater_id      bigint,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version         bigint DEFAULT 1 NOT NULL,
    deleted         boolean DEFAULT false NOT NULL,
    deleted_by      bigint
);

CREATE INDEX idx_doc_rel_source ON tb_document_relation(source_doc_id);
CREATE INDEX idx_doc_rel_target ON tb_document_relation(target_type, target_id);
