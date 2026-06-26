-- F-006: 跟踪摘要通知是否已分发，避免重复推送
ALTER TABLE tb_notification
    ADD COLUMN IF NOT EXISTS digest_dispatched BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS digest_dispatch_time TIMESTAMP NULL;

COMMENT ON COLUMN tb_notification.digest_dispatched IS '摘要通知是否已分发（仅用于 DIGEST 模式）';
COMMENT ON COLUMN tb_notification.digest_dispatch_time IS '摘要通知分发时间';

CREATE INDEX IF NOT EXISTS idx_notification_digest_dispatch
    ON tb_notification(digest_dispatched, create_time)
    WHERE deleted = FALSE;
