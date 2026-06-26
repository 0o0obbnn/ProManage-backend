-- F-001: 用户行为埋点原始事件表（MVP）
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

CREATE INDEX IF NOT EXISTS idx_user_event_occurred_at
    ON tb_user_event(occurred_at);
CREATE INDEX IF NOT EXISTS idx_user_event_org_event_time
    ON tb_user_event(organization_id, event_name, occurred_at);
CREATE INDEX IF NOT EXISTS idx_user_event_user_time
    ON tb_user_event(user_id, occurred_at);

COMMENT ON TABLE tb_user_event IS '用户行为埋点原始事件表';
COMMENT ON COLUMN tb_user_event.organization_id IS '组织ID';
COMMENT ON COLUMN tb_user_event.team_id IS '团队ID，可空';
COMMENT ON COLUMN tb_user_event.user_id IS '用户ID，可空';
COMMENT ON COLUMN tb_user_event.event_name IS '事件名称，如 document_created';
COMMENT ON COLUMN tb_user_event.properties_json IS '事件属性JSON';
COMMENT ON COLUMN tb_user_event.source IS '来源：web/mobile/api';
COMMENT ON COLUMN tb_user_event.occurred_at IS '事件发生时间';
COMMENT ON COLUMN tb_user_event.received_at IS '服务接收时间';
