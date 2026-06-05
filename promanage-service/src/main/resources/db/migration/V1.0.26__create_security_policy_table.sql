-- V1.0.26: 创建安全策略表
CREATE TABLE IF NOT EXISTS tb_security_policy (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    risk_level VARCHAR(16) NOT NULL DEFAULT 'LOW',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    organization_id BIGINT NULL,
    creator_id BIGINT NULL,
    updater_id BIGINT NULL,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_policy_org ON tb_security_policy(organization_id, deleted);

COMMENT ON TABLE tb_security_policy IS '安全策略配置表';
COMMENT ON COLUMN tb_security_policy.name IS '策略名称';
COMMENT ON COLUMN tb_security_policy.scope IS '作用域：GLOBAL/USER_SESSION/DOCUMENT等';
COMMENT ON COLUMN tb_security_policy.risk_level IS '风险等级：LOW/MEDIUM/HIGH/CRITICAL';
COMMENT ON COLUMN tb_security_policy.enabled IS '是否启用';
COMMENT ON COLUMN tb_security_policy.organization_id IS '组织ID';
