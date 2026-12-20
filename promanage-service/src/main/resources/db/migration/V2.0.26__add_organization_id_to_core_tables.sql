-- V2.0.26 — 补齐核心业务表的 organization_id 列（TD-02/M6 租户隔离漏洞修复）
-- 背景：ADR-0007 要求所有租户表经 TenantLineInnerInterceptor 隔离，但
--   tb_document / tb_test_execution / tb_comment 三表连 organization_id 列都没有；
--   tb_task / tb_test_case 有列但实体未映射、未纳入拦截器。
-- 本迁移：给缺列的 3 表加 organization_id（nullable + 回填 + 索引）。
-- 后续：实体加字段 + MyBatisPlusConfig.TENANT_TABLES 纳入 5 表。

-- ============ 1. tb_document：加列 + 从 project_id 回填 + 索引 ============
ALTER TABLE tb_document ADD COLUMN IF NOT EXISTS organization_id bigint;

-- 回填：通过 project_id 关联 tb_project.organization_id
UPDATE tb_document d
SET organization_id = (SELECT p.organization_id FROM tb_project p WHERE p.id = d.project_id)
WHERE d.organization_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_document_org ON tb_document (organization_id) WHERE (deleted = false);

-- ============ 2. tb_test_execution：加列 + 从 test_case_id 回填 + 索引 ============
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS organization_id bigint;

-- 回填：通过 test_case_id 关联 tb_test_case.organization_id
UPDATE tb_test_execution te
SET organization_id = (SELECT tc.organization_id FROM tb_test_case tc WHERE tc.id = te.test_case_id)
WHERE te.organization_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_test_execution_org ON tb_test_execution (organization_id);

-- ============ 3. tb_comment：加列 + 从 author_id 回填 + 索引 ============
ALTER TABLE tb_comment ADD COLUMN IF NOT EXISTS organization_id bigint;

-- 回填：通过 author_id 关联 tb_user.organization_id（评论作者的所属组织）
UPDATE tb_comment c
SET organization_id = (SELECT u.organization_id FROM tb_user u WHERE u.id = c.author_id)
WHERE c.organization_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_comment_org ON tb_comment (organization_id) WHERE (deleted = false);

-- 注：tb_task、tb_test_case 已有 organization_id 列（baseline），本迁移不动它们。
-- 注：organization_id 保持 nullable，因为历史数据可能无法关联到组织（如 project_id 指向已被删除的项目）。
--     TenantLineInnerInterceptor 会用 WHERE organization_id = ? 过滤，NULL 数据不会被任何租户看到
--     （SQL NULL 语义：NULL = ? 为 unknown，不通过过滤）。如需查跨租户数据，走 SUPER_ADMIN 专用路径。
