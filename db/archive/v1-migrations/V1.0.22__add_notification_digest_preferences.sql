-- F-006: 通知摘要偏好字段
ALTER TABLE tb_notification_rules
    ADD COLUMN IF NOT EXISTS digest_mode VARCHAR(32) NOT NULL DEFAULT 'INSTANT',
    ADD COLUMN IF NOT EXISTS digest_window_minutes INT NOT NULL DEFAULT 0;

COMMENT ON COLUMN tb_notification_rules.digest_mode IS '摘要模式：INSTANT, DIGEST_15M, DIGEST_1H, DIGEST_1D';
COMMENT ON COLUMN tb_notification_rules.digest_window_minutes IS '摘要窗口分钟数；INSTANT=0';
