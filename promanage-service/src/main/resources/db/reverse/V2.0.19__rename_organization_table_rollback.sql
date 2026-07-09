-- M1-03 回滚脚本: tb_organization → organizations 逆向还原
-- 警告: 仅在 V2.0.19 出问题时手动执行，Flyway 不自动执行

-- Step 1: 恢复 FK
DO $$ BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fk_org_audit_organization'
          AND conrelid = 'public.organization_audit_logs'::regclass
    ) THEN
        ALTER TABLE public.organization_audit_logs
            DROP CONSTRAINT fk_org_audit_organization;
    END IF;
END $$;

ALTER TABLE IF EXISTS public.tb_organization RENAME TO organizations;
ALTER SEQUENCE IF EXISTS public.tb_organization_id_seq RENAME TO organizations_id_seq;

ALTER TABLE public.organizations
    ALTER COLUMN id SET DEFAULT nextval('organizations_id_seq');

DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM pg_indexes WHERE indexname = 'idx_tb_org_deleted') THEN
        ALTER INDEX public.idx_tb_org_deleted RENAME TO idx_org_deleted;
    END IF;
END $$;

-- 恢复 FK 指向 organizations
ALTER TABLE public.organization_audit_logs
    ADD CONSTRAINT fk_org_audit_organization
    FOREIGN KEY (organization_id) REFERENCES public.organizations(id) ON DELETE CASCADE;

COMMENT ON TABLE public.organizations IS '组织/租户信息表（已回滚）';
