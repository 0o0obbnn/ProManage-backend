CREATE TABLE IF NOT EXISTS tb_notification_rules (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL DEFAULT 'IN_APP',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_rules_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_notification_rules_user_event_channel UNIQUE (user_id, event_type, channel)
);

CREATE INDEX idx_notification_rules_user ON tb_notification_rules(user_id);
CREATE INDEX idx_notification_rules_user_event ON tb_notification_rules(user_id, event_type);

COMMENT ON TABLE tb_notification_rules IS 'Notification rule configuration: controls which event types generate notifications for each user and through which channel';
COMMENT ON COLUMN tb_notification_rules.user_id IS 'Rule owner user ID';
COMMENT ON COLUMN tb_notification_rules.event_type IS 'Event type code, e.g. TASK_ASSIGNED, DOCUMENT_UPDATED';
COMMENT ON COLUMN tb_notification_rules.channel IS 'Notification channel: IN_APP, EMAIL, WEBHOOK';
COMMENT ON COLUMN tb_notification_rules.enabled IS 'Whether this rule is active';
