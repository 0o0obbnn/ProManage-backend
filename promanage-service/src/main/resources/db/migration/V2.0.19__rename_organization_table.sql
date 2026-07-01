-- M1-03: organizations → tb_organization 重命名 + 软删口径统一
-- 依赖: V2.0.1 已添加 deleted 布尔列并回填
-- 高风险: 必须配回滚脚本 V2.0.19__rollback.sql

-- =============================================================
-- Step 1: 重命名主表
-- =============================================================
ALTER TABLE IF EXISTS public.organizations RENAME TO tb_organization;

-- =============================================================
-- Step 2: 重命名序列
-- =============================================================
ALTER SEQUENCE IF EXISTS public.organizations_id_seq RENAME TO tb_organization_id_seq;

-- 更新序列与列的绑定
ALTER TABLE public.tb_organization
    ALTER COLUMN id SET DEFAULT nextval('tb_organization_id_seq');

-- =============================================================
-- Step 3: 重命名主键约束
-- =============================================================
DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'organizations_pkey'
          AND conrelid = 'public.tb_organization'::regclass
    ) THEN
        ALTER TABLE public.tb_organization
            RENAME CONSTRAINT organizations_pkey TO tb_organization_pkey;
    END IF;
END $$;

-- =============================================================
-- Step 4: 重命名唯一约束
-- =============================================================
DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'organizations_slug_key'
          AND conrelid = 'public.tb_organization'::regclass
    ) THEN
        ALTER TABLE public.tb_organization
            RENAME CONSTRAINT organizations_slug_key TO tb_organization_slug_key;
    END IF;
END $$;

-- =============================================================
-- Step 5: 重命名 CHECK 约束
-- =============================================================
DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_org_slug_format'
          AND conrelid = 'public.tb_organization'::regclass
    ) THEN
        ALTER TABLE public.tb_organization
            RENAME CONSTRAINT chk_org_slug_format TO chk_tb_org_slug_format;
    END IF;
END $$;

DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_org_subscription_plan'
          AND conrelid = 'public.tb_organization'::regclass
    ) THEN
        ALTER TABLE public.tb_organization
            RENAME CONSTRAINT chk_org_subscription_plan TO chk_tb_org_subscription_plan;
    END IF;
END $$;

-- =============================================================
-- Step 6: 更新 organization_audit_logs 的 FK 引用
-- =============================================================
DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fk_org_audit_organization'
          AND conrelid = 'public.organization_audit_logs'::regclass
    ) THEN
        ALTER TABLE public.organization_audit_logs
            DROP CONSTRAINT fk_org_audit_organization;
        ALTER TABLE public.organization_audit_logs
            ADD CONSTRAINT fk_org_audit_organization
            FOREIGN KEY (organization_id) REFERENCES public.tb_organization(id) ON DELETE CASCADE;
    END IF;
END $$;

-- =============================================================
-- Step 7: 重命名索引
-- =============================================================
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM pg_indexes WHERE indexname = 'idx_org_deleted') THEN
        ALTER INDEX public.idx_org_deleted RENAME TO idx_tb_org_deleted;
    END IF;
END $$;

-- =============================================================
-- Step 8: 软删口径确认 — deleted_at 数据已在 V2.0.1 回填到 deleted
-- 本步骤再次确保新数据完整（防 V2.0.1 未运行的边缘情况）
-- =============================================================
UPDATE public.tb_organization
SET deleted = true
WHERE deleted_at IS NOT NULL
  AND (deleted IS NULL OR deleted = false);

-- =============================================================
-- Step 9: 更新表注释
-- =============================================================
COMMENT ON TABLE public.tb_organization IS '组织/租户信息表（重命名自 organizations，规范化 tb_ 前缀）';

