-- 扩展文档锚点类型支持段落锚点
-- HEADING 和 PARAGRAPH 类型已在应用层支持，此迁移确保相关索引和注释更新

-- 更新锚点类型注释（如果表已存在）
ALTER TABLE tb_document_anchor
    MODIFY COLUMN anchor_type VARCHAR(32) NOT NULL DEFAULT 'HEADING' COMMENT '锚点类型: HEADING, PARAGRAPH';

-- 确保文档ID和锚点键的联合查询性能
CREATE INDEX IF NOT EXISTS idx_document_anchor_type ON tb_document_anchor(document_id, anchor_type);
