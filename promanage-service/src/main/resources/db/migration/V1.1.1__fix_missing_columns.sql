-- V1.1.1: 补齐因 baseline 跳过早期迁移而缺失的列
-- 所有操作使用 IF NOT EXISTS / DO $$ 保证幂等性

-- =====================================================
-- 1. tb_project 缺失列修复
-- =====================================================
ALTER TABLE tb_project
    ADD COLUMN IF NOT EXISTS organization_id BIGINT,
    ADD COLUMN IF NOT EXISTS priority INTEGER DEFAULT 2,
    ADD COLUMN IF NOT EXISTS progress INTEGER DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tags VARCHAR(500),
    ADD COLUMN IF NOT EXISTS cover_image VARCHAR(500),
    ADD COLUMN IF NOT EXISTS type VARCHAR(50),
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT;

-- 时间戳列名统一：如果只有 create_time/update_time 则添加 created_at/updated_at
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_project' AND column_name='created_at') THEN
        ALTER TABLE tb_project ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_project' AND column_name='updated_at') THEN
        ALTER TABLE tb_project ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;

-- =====================================================
-- 2. tb_role_permission 缺失列修复
-- =====================================================
ALTER TABLE tb_role_permission
    ADD COLUMN IF NOT EXISTS organization_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT,
    ADD COLUMN IF NOT EXISTS creator_id BIGINT,
    ADD COLUMN IF NOT EXISTS updater_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_role_permission' AND column_name='created_at') THEN
        ALTER TABLE tb_role_permission ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_role_permission' AND column_name='updated_at') THEN
        ALTER TABLE tb_role_permission ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;

-- =====================================================
-- 3. tb_role 缺失列修复
-- =====================================================
ALTER TABLE tb_role
    ADD COLUMN IF NOT EXISTS organization_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_role' AND column_name='created_at') THEN
        ALTER TABLE tb_role ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_role' AND column_name='updated_at') THEN
        ALTER TABLE tb_role ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;

-- =====================================================
-- 4. tb_permission 缺失列修复
-- =====================================================
ALTER TABLE tb_permission
    ADD COLUMN IF NOT EXISTS organization_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_permission' AND column_name='created_at') THEN
        ALTER TABLE tb_permission ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_permission' AND column_name='updated_at') THEN
        ALTER TABLE tb_permission ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;

-- =====================================================
-- 5. tb_task 缺失列修复
-- =====================================================
ALTER TABLE tb_task
    ADD COLUMN IF NOT EXISTS organization_id BIGINT,
    ADD COLUMN IF NOT EXISTS reporter_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT,
    ADD COLUMN IF NOT EXISTS updater_id BIGINT,
    ADD COLUMN IF NOT EXISTS completion_percentage INTEGER DEFAULT 0;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_task' AND column_name='created_at') THEN
        ALTER TABLE tb_task ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_task' AND column_name='updated_at') THEN
        ALTER TABLE tb_task ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;

-- =====================================================
-- 6. tb_user 缺失列修复
-- =====================================================
ALTER TABLE tb_user
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS deleted_by BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_user' AND column_name='created_at') THEN
        ALTER TABLE tb_user ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='tb_user' AND column_name='updated_at') THEN
        ALTER TABLE tb_user ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
END $$;
