CREATE TABLE IF NOT EXISTS tb_document_access_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    access_type VARCHAR(20) NOT NULL DEFAULT 'VIEW',
    accessed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_access_logs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_access_logs_document FOREIGN KEY (document_id) REFERENCES tb_document(id) ON DELETE CASCADE
);

CREATE INDEX idx_access_logs_user ON tb_document_access_logs(user_id);
CREATE INDEX idx_access_logs_document ON tb_document_access_logs(document_id);
CREATE INDEX idx_access_logs_user_accessed ON tb_document_access_logs(user_id, accessed_at DESC);

COMMENT ON TABLE tb_document_access_logs IS '文档访问日志，记录用户对文档的查看、编辑、下载行为';
COMMENT ON COLUMN tb_document_access_logs.user_id IS '访问用户ID';
COMMENT ON COLUMN tb_document_access_logs.document_id IS '被访问的文档ID';
COMMENT ON COLUMN tb_document_access_logs.access_type IS '访问类型: VIEW, EDIT, DOWNLOAD';
COMMENT ON COLUMN tb_document_access_logs.accessed_at IS '访问时间';
