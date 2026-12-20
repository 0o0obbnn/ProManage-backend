-- V1.1.5: 修复 tb_test_case 表缺失的组织/审计列，以及 tb_task 表的 progress_percentage 字段

-- 1. 修复 tb_test_case 表缺失列
ALTER TABLE tb_test_case
    ADD COLUMN IF NOT EXISTS organization_id BIGINT DEFAULT 1,
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT;

-- 将已有数据的 created_at 和 updated_at 用 create_time 和 update_time 回填
UPDATE tb_test_case SET created_at = create_time WHERE created_at IS NULL;
UPDATE tb_test_case SET updated_at = update_time WHERE updated_at IS NULL;

-- 2. 修复 tb_task 表的 progress_percentage 列
ALTER TABLE tb_task
    ADD COLUMN IF NOT EXISTS progress_percentage INTEGER DEFAULT 0;

-- 回填 progress_percentage 为 completion_percentage 的值（如果存在且非空）
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_task' AND column_name='completion_percentage') THEN
        UPDATE tb_task SET progress_percentage = completion_percentage WHERE progress_percentage = 0 AND completion_percentage IS NOT NULL;
    END IF;
END $$;
