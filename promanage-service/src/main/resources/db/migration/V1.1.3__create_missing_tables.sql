-- V1.1.3: 创建被 baseline 跳过且在 PostgreSQL 中缺失的核心表

-- 1. 创建 tb_notification 表
CREATE TABLE IF NOT EXISTS tb_notification (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(100) NOT NULL,
    title VARCHAR(255),
    content TEXT,
    related_id BIGINT,
    related_type VARCHAR(100),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    digest_dispatched BOOLEAN NOT NULL DEFAULT FALSE,
    digest_dispatch_time TIMESTAMP,
    organization_id BIGINT DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. 创建 tb_notification_rules 表
CREATE TABLE IF NOT EXISTS tb_notification_rules (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL DEFAULT 'IN_APP',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    digest_mode VARCHAR(32) NOT NULL DEFAULT 'INSTANT',
    digest_window_minutes INT NOT NULL DEFAULT 0,
    organization_id BIGINT DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notification_rules_user_event_channel UNIQUE (user_id, event_type, channel)
);

-- 3. 创建 tb_user_event 表
CREATE TABLE IF NOT EXISTS tb_user_event (
    event_id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    team_id BIGINT NULL,
    user_id BIGINT NULL,
    event_name VARCHAR(64) NOT NULL,
    properties_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    source VARCHAR(16) NOT NULL DEFAULT 'api',
    occurred_at TIMESTAMP NOT NULL,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. 创建 tb_license 表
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

-- 5. 创建 tb_usage_snapshot 表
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
