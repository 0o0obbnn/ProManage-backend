-- ================================================================
-- ProManage Database Migration V1.0.7
-- Description: Create subscription and document attachment tables
-- Author: ProManage Team
-- Date: 2025-10-10
-- ================================================================

-- ================================================================
-- Section 1: Subscription Table
-- ================================================================

CREATE TABLE tb_subscription (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    plan VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    auto_renew BOOLEAN DEFAULT FALSE,
    start_at TIMESTAMP,
    end_at TIMESTAMP,
    creator_id BIGINT,
    updater_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_subscription_user
        FOREIGN KEY(user_id)
        REFERENCES tb_user(id)
        ON DELETE CASCADE
);

COMMENT ON TABLE tb_subscription IS '订阅表';
COMMENT ON COLUMN tb_subscription.id IS '主键ID';
COMMENT ON COLUMN tb_subscription.user_id IS '用户ID';
COMMENT ON COLUMN tb_subscription.plan IS '套餐类型: FREE/PRO/ENTERPRISE';
COMMENT ON COLUMN tb_subscription.status IS '订阅状态: ACTIVE/EXPIRED/CANCELLED';
COMMENT ON COLUMN tb_subscription.auto_renew IS '是否自动续费';
COMMENT ON COLUMN tb_subscription.start_at IS '订阅开始时间';
COMMENT ON COLUMN tb_subscription.end_at IS '订阅结束时间';
COMMENT ON COLUMN tb_subscription.creator_id IS '创建人ID';
COMMENT ON COLUMN tb_subscription.updater_id IS '更新人ID';
COMMENT ON COLUMN tb_subscription.deleted IS '逻辑删除标志';
COMMENT ON COLUMN tb_subscription.deleted_by IS '删除人ID';
COMMENT ON COLUMN tb_subscription.version IS '乐观锁版本号';
COMMENT ON COLUMN tb_subscription.create_time IS '创建时间';
COMMENT ON COLUMN tb_subscription.update_time IS '更新时间';

-- Indexes for subscription table
CREATE INDEX idx_subscription_user_id ON tb_subscription(user_id) WHERE deleted = FALSE;
CREATE INDEX idx_subscription_status ON tb_subscription(status) WHERE deleted = FALSE;
CREATE INDEX idx_subscription_plan ON tb_subscription(plan) WHERE deleted = FALSE;
CREATE INDEX idx_subscription_end_at ON tb_subscription(end_at) WHERE deleted = FALSE;
CREATE INDEX idx_subscription_create_time ON tb_subscription(create_time DESC);

-- Trigger for auto-updating update_time
CREATE TRIGGER update_subscription_modtime
    BEFORE UPDATE ON tb_subscription
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

-- ================================================================
-- Section 2: Document Attachment Table
-- ================================================================

CREATE TABLE tb_document_attachment (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_size BIGINT,
    mime_type VARCHAR(100),
    uploader_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_document_attachment_document
        FOREIGN KEY(document_id)
        REFERENCES tb_document(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_document_attachment_uploader
        FOREIGN KEY(uploader_id)
        REFERENCES tb_user(id)
        ON DELETE SET NULL
);

COMMENT ON TABLE tb_document_attachment IS '文档附件表';
COMMENT ON COLUMN tb_document_attachment.id IS '主键ID';
COMMENT ON COLUMN tb_document_attachment.document_id IS '文档ID';
COMMENT ON COLUMN tb_document_attachment.file_name IS '文件名';
COMMENT ON COLUMN tb_document_attachment.file_path IS '文件路径/URL';
COMMENT ON COLUMN tb_document_attachment.file_size IS '文件大小(字节)';
COMMENT ON COLUMN tb_document_attachment.mime_type IS '文件MIME类型';
COMMENT ON COLUMN tb_document_attachment.uploader_id IS '上传人ID';
COMMENT ON COLUMN tb_document_attachment.deleted IS '逻辑删除标志';
COMMENT ON COLUMN tb_document_attachment.deleted_by IS '删除人ID';
COMMENT ON COLUMN tb_document_attachment.creator_id IS '创建人ID';
COMMENT ON COLUMN tb_document_attachment.updater_id IS '更新人ID';
COMMENT ON COLUMN tb_document_attachment.version IS '乐观锁版本号';
COMMENT ON COLUMN tb_document_attachment.create_time IS '创建时间';
COMMENT ON COLUMN tb_document_attachment.update_time IS '更新时间';

-- Indexes for document attachment table
CREATE INDEX idx_document_attachment_document_id ON tb_document_attachment(document_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_attachment_uploader_id ON tb_document_attachment(uploader_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_attachment_create_time ON tb_document_attachment(create_time DESC);

-- Trigger for auto-updating update_time
CREATE TRIGGER update_document_attachment_modtime
    BEFORE UPDATE ON tb_document_attachment
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

-- ================================================================
-- Migration Complete
-- ================================================================
