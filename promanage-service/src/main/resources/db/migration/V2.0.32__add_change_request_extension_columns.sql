-- D2 修复：补 ChangeRequest + ChangeRequestApproval 实体已定义但 DB 表缺失的扩展列。
-- 承重墙 #5（表变更同步实体）：变更请求创建/更新写这些字段时不再在 PostgreSQL 崩（column does not exist）。
-- 这些是变更管理（ITIL）标准字段，Controller/DTO 已实现写入，仅 DB 迁移漏建。
-- H2 + PostgreSQL 双兼容：标准类型 + ADD COLUMN IF NOT EXISTS（幂等，可重入）。

-- ===== tb_change_request：变更管理扩展字段 =====
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS impact_level VARCHAR(50);
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS assignee_id BIGINT;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS implementation_date DATE;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS tags VARCHAR(500);
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS rollback_plan TEXT;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS test_strategy TEXT;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS implemented_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE public.tb_change_request ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE;

-- ===== tb_change_request_approval：审批扩展字段 =====
ALTER TABLE public.tb_change_request_approval ADD COLUMN IF NOT EXISTS approver_name VARCHAR(100);
ALTER TABLE public.tb_change_request_approval ADD COLUMN IF NOT EXISTS approval_step VARCHAR(50);
ALTER TABLE public.tb_change_request_approval ADD COLUMN IF NOT EXISTS approval_level INTEGER;
