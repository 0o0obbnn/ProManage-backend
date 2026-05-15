-- ================================================================
-- ProManage Database Migration V1.0.15
-- Description: Align change impact analysis persistence with explainable API contract
-- Author: ProManage Team
-- Date: 2026-05-15
-- ================================================================

ALTER TABLE tb_change_request_impact
    RENAME COLUMN impact_type TO entity_type;

ALTER TABLE tb_change_request_impact
    RENAME COLUMN impact_target_id TO entity_id;

ALTER TABLE tb_change_request_impact
    ADD COLUMN entity_title VARCHAR(255),
    ADD COLUMN impact_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    ADD COLUMN confidence_score NUMERIC(4, 3) NOT NULL DEFAULT 0.500,
    ADD COLUMN is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN verified_by BIGINT,
    ADD COLUMN verified_at TIMESTAMP,
    ADD COLUMN analysis_version VARCHAR(30) NOT NULL DEFAULT 'v1.0',
    ADD COLUMN analysis_details TEXT,
    ADD COLUMN is_valid BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN creator_id BIGINT,
    ADD COLUMN updater_id BIGINT,
    ADD COLUMN deleted_by BIGINT,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE tb_change_request_impact
    ADD CONSTRAINT chk_change_impact_entity_type
        CHECK (entity_type IN ('TASK', 'DOCUMENT', 'TEST_CASE', 'PROJECT', 'USER', 'SYSTEM')),
    ADD CONSTRAINT chk_change_impact_level
        CHECK (impact_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    ADD CONSTRAINT chk_change_impact_confidence
        CHECK (confidence_score >= 0 AND confidence_score <= 1);

DROP INDEX IF EXISTS idx_change_impact_type_target;

CREATE INDEX idx_change_impact_entity_type_id
    ON tb_change_request_impact(entity_type, entity_id)
    WHERE deleted = FALSE;

CREATE INDEX idx_change_impact_level
    ON tb_change_request_impact(impact_level)
    WHERE deleted = FALSE;

CREATE INDEX idx_change_impact_confidence
    ON tb_change_request_impact(confidence_score DESC)
    WHERE deleted = FALSE;

CREATE TRIGGER update_change_request_impact_modtime
    BEFORE UPDATE ON tb_change_request_impact
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

COMMENT ON COLUMN tb_change_request_impact.entity_type IS '受影响实体类型: TASK, DOCUMENT, TEST_CASE, PROJECT, USER, SYSTEM';
COMMENT ON COLUMN tb_change_request_impact.entity_id IS '受影响实体ID';
COMMENT ON COLUMN tb_change_request_impact.entity_title IS '受影响实体标题';
COMMENT ON COLUMN tb_change_request_impact.impact_level IS '影响程度: LOW, MEDIUM, HIGH, CRITICAL';
COMMENT ON COLUMN tb_change_request_impact.confidence_score IS '置信度分数，范围0到1';
COMMENT ON COLUMN tb_change_request_impact.is_verified IS '是否已人工验证';
COMMENT ON COLUMN tb_change_request_impact.analysis_version IS '分析算法版本';
COMMENT ON COLUMN tb_change_request_impact.analysis_details IS '分析详情JSON文本，包含匹配信号和算法元数据';
COMMENT ON COLUMN tb_change_request_impact.is_valid IS '影响分析人工验证结果';

-- ================================================================
-- Migration Complete
-- ================================================================
