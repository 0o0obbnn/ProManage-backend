-- F-003: 操作审计日志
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

CREATE INDEX IF NOT EXISTS idx_audit_log_occurred_at
    ON tb_audit_log(occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_actor_time
    ON tb_audit_log(actor_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_resource
    ON tb_audit_log(resource_type, resource_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_org_time
    ON tb_audit_log(organization_id, occurred_at);

COMMENT ON TABLE tb_audit_log IS '操作审计日志';
COMMENT ON COLUMN tb_audit_log.organization_id IS '组织ID';
COMMENT ON COLUMN tb_audit_log.actor_id IS '操作者用户ID';
COMMENT ON COLUMN tb_audit_log.actor_type IS '操作者类型：USER/SYSTEM/API_TOKEN';
COMMENT ON COLUMN tb_audit_log.action IS '动作类型：CREATE/UPDATE/DELETE/READ_SENSITIVE/...';
COMMENT ON COLUMN tb_audit_log.resource_type IS '资源类型：Document/Task/User等';
COMMENT ON COLUMN tb_audit_log.resource_id IS '资源标识';
COMMENT ON COLUMN tb_audit_log.ip_address IS '客户端IP';
COMMENT ON COLUMN tb_audit_log.user_agent IS '客户端UA';
COMMENT ON COLUMN tb_audit_log.payload_hash IS '请求负载哈希（SHA-256）';
COMMENT ON COLUMN tb_audit_log.result IS '执行结果：SUCCESS/FAILURE/DENIED';
COMMENT ON COLUMN tb_audit_log.error_code IS '失败错误码或异常类型';
COMMENT ON COLUMN tb_audit_log.occurred_at IS '事件发生时间';
