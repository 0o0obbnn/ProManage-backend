-- Add Slack and Teams webhook URL columns to notification rules table
ALTER TABLE tb_notification_rules
    ADD COLUMN slack_webhook_url VARCHAR(512) NULL COMMENT 'Slack incoming webhook URL',
    ADD COLUMN teams_webhook_url VARCHAR(512) NULL COMMENT 'Teams incoming webhook URL';
