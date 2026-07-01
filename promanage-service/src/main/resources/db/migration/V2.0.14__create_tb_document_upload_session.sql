-- V2.0.14 — tb_document_upload_session（P0-1 文档域，断点续传）
-- 大文件分片上传会话，记录已上传分片以支持断点续传。
CREATE SEQUENCE IF NOT EXISTS tb_document_upload_session_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_document_upload_session (
    id              bigint DEFAULT nextval('tb_document_upload_session_id_seq') NOT NULL PRIMARY KEY,
    upload_id       varchar(64)  NOT NULL,
    project_id      bigint,
    file_name       varchar(512) NOT NULL,
    file_size       bigint       NOT NULL,
    chunk_size      integer      NOT NULL,
    uploaded_chunks text,                           -- JSON 已上传分片索引
    status          integer      DEFAULT 0 NOT NULL,-- 0进行中 1完成 2取消
    storage_key     varchar(512),
    user_id         bigint       NOT NULL,
    organization_id bigint DEFAULT 1,
    creator_id      bigint,
    updater_id      bigint,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version         bigint DEFAULT 1 NOT NULL,
    deleted         boolean DEFAULT false NOT NULL,
    deleted_by      bigint
);

CREATE UNIQUE INDEX uk_upload_id ON tb_document_upload_session(upload_id);
