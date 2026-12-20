-- V2.0.34 — 修复 V2.0.6~V2.0.17 批次表的时间列名断层（P0）
-- 背景：该批次建表用 created_at/updated_at，而对应实体继承 BaseEntity（映射 create_time/update_time），
--       生产 PG 上这些实体的 INSERT/SELECT 会因列不存在而失败。H2 联调环境已实测暴露（tb_task_time_tracking）。
-- 策略：幂等补列 + 从旧列回填，保留旧列不删（含审计历史，回退仅需停用新列）。
-- 影响表：tb_comment, tb_event_outbox, tb_event_consumed, tb_job, tb_document_folder,
--         tb_document_relation, tb_document_anchor, tb_document_edit_session,
--         tb_document_upload_session, tb_test_plan, tb_bug, tb_bug_activity, tb_task_time_tracking

-- ============ 1. 补列（幂等） ============
ALTER TABLE tb_comment ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_comment ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_event_outbox ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_event_outbox ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_event_consumed ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_event_consumed ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_job ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_job ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_document_folder ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_document_folder ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_document_relation ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_document_relation ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_document_anchor ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_document_anchor ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_document_edit_session ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_document_edit_session ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_document_upload_session ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_document_upload_session ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_test_plan ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_test_plan ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_bug ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_bug ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_bug_activity ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_bug_activity ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE tb_task_time_tracking ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE tb_task_time_tracking ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;

-- ============ 2. 回填（仅对 NULL 行，幂等） ============
UPDATE tb_comment SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_event_outbox SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_job SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_document_folder SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_document_relation SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_document_anchor SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_document_edit_session SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_document_upload_session SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_test_plan SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_bug SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_bug_activity SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;
UPDATE tb_task_time_tracking SET create_time = COALESCE(create_time, created_at), update_time = COALESCE(update_time, updated_at) WHERE create_time IS NULL OR update_time IS NULL;

-- ============ 3. 实体列漂移修复（实弹联调发现：DocumentFolder.description 生产缺失） ============
ALTER TABLE tb_document_folder ADD COLUMN IF NOT EXISTS description VARCHAR(500);
ALTER TABLE tb_document ADD COLUMN IF NOT EXISTS description VARCHAR(500);

-- ============ 4. NOT NULL 收口（回填后） ============
ALTER TABLE tb_comment ALTER COLUMN create_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_comment ALTER COLUMN update_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_bug ALTER COLUMN create_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_bug ALTER COLUMN update_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_test_plan ALTER COLUMN create_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_test_plan ALTER COLUMN update_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_task_time_tracking ALTER COLUMN create_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_task_time_tracking ALTER COLUMN update_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_document_folder ALTER COLUMN create_time SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tb_document_folder ALTER COLUMN update_time SET DEFAULT CURRENT_TIMESTAMP;
