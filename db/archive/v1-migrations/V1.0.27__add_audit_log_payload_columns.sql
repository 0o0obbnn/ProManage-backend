-- V1.0.27: 审计日志表新增 before_payload 和 after_payload 字段
-- 确保 tb_audit_log 表存在（如果 baseline 跳过了 V1.0.21）
CREATE TABLE IF NOT EXISTS tb_audit_log (
    audit_id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NULL,
    actor_id BIGINT NULL,
    actor_type VARCHAR(16) NOT NULL DEFAULT 'SYSTEM',
    action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(64) NULL,
    ip_address VARCHAR(64) NULL,
    user_agent VARCHAR(512) NULL,
    payload_hash CHAR(64) NULL,
    result VARCHAR(16) NOT NULL,
    error_code VARCHAR(64) NULL,
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_log_occurred_at ON tb_audit_log(occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_actor_time ON tb_audit_log(actor_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_resource ON tb_audit_log(resource_type, resource_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_org_time ON tb_audit_log(organization_id, occurred_at);

ALTER TABLE tb_audit_log
    ADD COLUMN IF NOT EXISTS before_payload JSONB,
    ADD COLUMN IF NOT EXISTS after_payload JSONB;

COMMENT ON COLUMN tb_audit_log.before_payload IS '变更前负载数据(JSON格式)';
COMMENT ON COLUMN tb_audit_log.after_payload IS '变更后负载数据(JSON格式)';
