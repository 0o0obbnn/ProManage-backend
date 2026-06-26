-- ================================================================
-- ProManage Database Migration V1.0.10
-- Description: Create document relations table
-- Author: ProManage Team
-- Date: 2025-10-12
-- ================================================================

CREATE TABLE tb_document_relation (
    id BIGSERIAL PRIMARY KEY,
    source_document_id BIGINT NOT NULL,
    target_document_id BIGINT NOT NULL,
    relation_type VARCHAR(50) NOT NULL,
    description VARCHAR(500),
    creator_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_document_relation_source
        FOREIGN KEY(source_document_id)
        REFERENCES tb_document(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_document_relation_target
        FOREIGN KEY(target_document_id)
        REFERENCES tb_document(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_document_relation_creator
        FOREIGN KEY(creator_id)
        REFERENCES tb_user(id)
        ON DELETE SET NULL
);

COMMENT ON TABLE tb_document_relation IS '文档关联关系表';
COMMENT ON COLUMN tb_document_relation.id IS '主键ID';
COMMENT ON COLUMN tb_document_relation.source_document_id IS '源文档ID';
COMMENT ON COLUMN tb_document_relation.target_document_id IS '目标文档ID';
COMMENT ON COLUMN tb_document_relation.relation_type IS '关联类型: REFERENCES/DEPENDS_ON/RELATED_TO';
COMMENT ON COLUMN tb_document_relation.description IS '关系描述';
COMMENT ON COLUMN tb_document_relation.creator_id IS '创建人ID';
COMMENT ON COLUMN tb_document_relation.deleted IS '逻辑删除标志';
COMMENT ON COLUMN tb_document_relation.deleted_by IS '删除人ID';
COMMENT ON COLUMN tb_document_relation.create_time IS '创建时间';
COMMENT ON COLUMN tb_document_relation.update_time IS '更新时间';

-- Indexes
CREATE INDEX idx_document_relation_source ON tb_document_relation(source_document_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_relation_target ON tb_document_relation(target_document_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_relation_type ON tb_document_relation(relation_type) WHERE deleted = FALSE;
CREATE UNIQUE INDEX uq_document_relation_pair ON tb_document_relation(source_document_id, target_document_id, relation_type) WHERE deleted = FALSE;
CREATE INDEX idx_document_relation_create_time ON tb_document_relation(create_time DESC);

-- Trigger for auto-updating update_time
CREATE TRIGGER update_document_relation_modtime
    BEFORE UPDATE ON tb_document_relation
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

-- ================================================================
-- Migration Complete
-- ================================================================
