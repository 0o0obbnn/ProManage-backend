-- ================================================================
-- ProManage Database Migration V1.0.14
-- Description: Create document anchors table for deep linking
-- Author: ProManage Team
-- Date: 2025-10-16
-- ================================================================

CREATE TABLE tb_document_anchor (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    anchor_key VARCHAR(255) NOT NULL,
    anchor_type VARCHAR(30) NOT NULL DEFAULT 'HEADING',
    source_text TEXT,
    line_number INTEGER,
    creator_id BIGINT,
    updater_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_document_anchor_document
        FOREIGN KEY(document_id)
        REFERENCES tb_document(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_document_anchor_type
        CHECK (anchor_type IN ('HEADING'))
);

COMMENT ON TABLE tb_document_anchor IS '文档锚点表 - 文档内标题锚点，用于深链接定位';
COMMENT ON COLUMN tb_document_anchor.id IS '主键ID';
COMMENT ON COLUMN tb_document_anchor.document_id IS '所属文档ID';
COMMENT ON COLUMN tb_document_anchor.anchor_key IS '锚点键（slug形式）';
COMMENT ON COLUMN tb_document_anchor.anchor_type IS '锚点类型: HEADING';
COMMENT ON COLUMN tb_document_anchor.source_text IS '原始标题文本';
COMMENT ON COLUMN tb_document_anchor.line_number IS '近似行号';
COMMENT ON COLUMN tb_document_anchor.creator_id IS '创建人ID';
COMMENT ON COLUMN tb_document_anchor.updater_id IS '更新人ID';
COMMENT ON COLUMN tb_document_anchor.deleted IS '逻辑删除标志';
COMMENT ON COLUMN tb_document_anchor.deleted_by IS '删除人ID';
COMMENT ON COLUMN tb_document_anchor.version IS '乐观锁版本号';
COMMENT ON COLUMN tb_document_anchor.create_time IS '创建时间';
COMMENT ON COLUMN tb_document_anchor.update_time IS '更新时间';

-- Indexes
CREATE INDEX idx_document_anchor_document_id ON tb_document_anchor(document_id) WHERE deleted = FALSE;
CREATE UNIQUE INDEX uq_document_anchor_doc_key
    ON tb_document_anchor(document_id, anchor_key)
    WHERE deleted = FALSE;

-- Trigger for auto-updating update_time
CREATE TRIGGER update_document_anchor_modtime
    BEFORE UPDATE ON tb_document_anchor
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

-- ================================================================
-- Migration Complete
-- ================================================================
