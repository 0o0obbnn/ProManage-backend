-- Add webhook_url column to notification_rules for webhook delivery configuration
ALTER TABLE tb_notification_rules ADD COLUMN IF NOT EXISTS webhook_url VARCHAR(512);

COMMENT ON COLUMN tb_notification_rules.webhook_url IS 'Webhook URL for external notification delivery (used when channel=WEBHOOK)';
