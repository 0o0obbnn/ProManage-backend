-- V1.1.2: 补全 tb_user 缺失的 organization_id 列，并回填存量数据的默认 organization_id 为 1

-- 1. 修复 tb_user 缺失 organization_id 的问题
ALTER TABLE tb_user ADD COLUMN IF NOT EXISTS organization_id BIGINT;

-- 2. 为存量数据回填默认的 organization_id = 1
UPDATE tb_project SET organization_id = 1 WHERE organization_id IS NULL;
UPDATE tb_role SET organization_id = 1 WHERE organization_id IS NULL;
UPDATE tb_permission SET organization_id = 1 WHERE organization_id IS NULL;
UPDATE tb_role_permission SET organization_id = 1 WHERE organization_id IS NULL;
UPDATE tb_task SET organization_id = 1 WHERE organization_id IS NULL;
UPDATE tb_user SET organization_id = 1 WHERE organization_id IS NULL;
