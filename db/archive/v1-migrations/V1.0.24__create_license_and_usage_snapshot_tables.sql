-- F-002: 商业化基线 - 许可证与用量快照

CREATE TABLE IF NOT EXISTS tb_license (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    plan_type VARCHAR(32) NOT NULL,
    seats_quota INT NOT NULL DEFAULT 0,
    valid_until TIMESTAMP NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'TRIAL',
    trial_start_at TIMESTAMP NULL,
    trial_end_at TIMESTAMP NULL,
    creator_id BIGINT NULL,
    updater_id BIGINT NULL,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_license_org ON tb_license(organization_id);
CREATE INDEX IF NOT EXISTS idx_license_status ON tb_license(status);

COMMENT ON TABLE tb_license IS '组织许可证信息';
COMMENT ON COLUMN tb_license.organization_id IS '组织ID';
COMMENT ON COLUMN tb_license.plan_type IS '套餐类型：FREE/PRO/ENTERPRISE';
COMMENT ON COLUMN tb_license.seats_quota IS '席位配额';
COMMENT ON COLUMN tb_license.valid_until IS '有效期截止时间';
COMMENT ON COLUMN tb_license.status IS '许可证状态：TRIAL/ACTIVE/EXPIRED/REVOKED';
COMMENT ON COLUMN tb_license.trial_start_at IS '试用开始时间';
COMMENT ON COLUMN tb_license.trial_end_at IS '试用结束时间';

CREATE TABLE IF NOT EXISTS tb_usage_snapshot (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    active_seats INT NOT NULL DEFAULT 0,
    storage_bytes BIGINT NOT NULL DEFAULT 0,
    api_calls BIGINT NOT NULL DEFAULT 0,
    creator_id BIGINT NULL,
    updater_id BIGINT NULL,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_usage_snapshot_org_date
    ON tb_usage_snapshot(organization_id, snapshot_date);

CREATE INDEX IF NOT EXISTS idx_usage_snapshot_org_date
    ON tb_usage_snapshot(organization_id, snapshot_date DESC);

COMMENT ON TABLE tb_usage_snapshot IS '组织每日用量快照';
COMMENT ON COLUMN tb_usage_snapshot.organization_id IS '组织ID';
COMMENT ON COLUMN tb_usage_snapshot.snapshot_date IS '快照日期';
COMMENT ON COLUMN tb_usage_snapshot.active_seats IS '活跃席位数';
COMMENT ON COLUMN tb_usage_snapshot.storage_bytes IS '已用存储字节数';
COMMENT ON COLUMN tb_usage_snapshot.api_calls IS 'API调用次数';
