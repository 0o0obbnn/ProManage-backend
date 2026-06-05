-- V1.1.7: 为 tb_test_execution 添加审计列，为 tb_task 添加 document_ids

-- 1. 修复 tb_test_execution 审计字段
ALTER TABLE tb_test_execution
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT,
    ADD COLUMN IF NOT EXISTS creator_id BIGINT,
    ADD COLUMN IF NOT EXISTS updater_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- 用已有的 create_time 回填 created_at
UPDATE tb_test_execution SET created_at = create_time WHERE created_at IS NULL;

-- 2. 修复 tb_task 表的 document_ids 字段
ALTER TABLE tb_task
    ADD COLUMN IF NOT EXISTS document_ids VARCHAR(500);
