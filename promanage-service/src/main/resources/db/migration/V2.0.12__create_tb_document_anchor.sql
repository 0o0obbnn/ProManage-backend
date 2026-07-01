-- V2.0.12 — tb_document_anchor（P0-1 文档域）
-- 文档锚点（标题/段落标识），用于评论锚定、变更精确定位。
CREATE SEQUENCE IF NOT EXISTS tb_document_anchor_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_document_anchor (
    id              bigint DEFAULT nextval('tb_document_anchor_id_seq') NOT NULL PRIMARY KEY,
    document_id     bigint       NOT NULL,
    anchor_key      varchar(128) NOT NULL,          -- 标题/段落锚点标识
    label           varchar(255),
    position        integer,                        -- 段落序号/偏移
    organization_id bigint DEFAULT 1,
    creator_id      bigint,
    updater_id      bigint,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version         bigint DEFAULT 1 NOT NULL,
    deleted         boolean DEFAULT false NOT NULL,
    deleted_by      bigint
);

CREATE UNIQUE INDEX uk_doc_anchor ON tb_document_anchor(document_id, anchor_key);
