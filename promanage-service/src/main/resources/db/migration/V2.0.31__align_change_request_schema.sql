-- V2.0.31 — 对齐 ChangeRequest/Approval 实体与 DB schema（D2-a 修复）
-- 实体字段被 ChangeRequestController/SearchController/前端广泛使用，但 DB 缺列 → 写操作崩。
-- 策略 = 补 DB 列对齐实体（非删字段，承重墙#5 最小化，仅加可空列）。
-- 真 PG 验收延后 Task 7（Docker 不可用，当前用 H2 迁移测试覆盖）。

-- tb_change_request 补 7 列
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS impact_level VARCHAR(32);
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS assignee_id BIGINT;
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS implementation_date DATE;
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS tags VARCHAR(500);
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS implemented_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE tb_change_request ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE;

-- tb_change_request_approval 补 3 列
ALTER TABLE tb_change_request_approval ADD COLUMN IF NOT EXISTS approver_name VARCHAR(100);
ALTER TABLE tb_change_request_approval ADD COLUMN IF NOT EXISTS approval_step VARCHAR(50);
ALTER TABLE tb_change_request_approval ADD COLUMN IF NOT EXISTS approval_level INTEGER;
