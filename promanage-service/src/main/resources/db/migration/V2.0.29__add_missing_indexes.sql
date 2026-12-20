-- V2.0.29 — 补齐缺失的关键索引（PR-4 / D2 性能修复）
-- 背景：静态审查发现 3 个高频查询路径缺少索引，导致全表扫描：
--   (1) tb_notification: WHERE user_id + deleted + is_read（通知列表查询，每用户每次请求）
--   (2) tb_user_event: WHERE organization_id + occurred_at（活跃用户统计）
--   (3) tb_test_execution: JOIN test_case_id（测试用例执行记录关联，FK 无自动索引）

-- 1. tb_notification：覆盖「查询用户未读未删除通知」的高频路径
CREATE INDEX IF NOT EXISTS idx_notification_user ON tb_notification (user_id, deleted, is_read);

-- 2. tb_user_event：覆盖「按组织+时间范围统计活跃用户/团队」
CREATE INDEX IF NOT EXISTS idx_user_event_org_time ON tb_user_event (organization_id, occurred_at DESC);

-- 3. tb_test_execution：JOIN test_case_id（PostgreSQL 不为 FK 自动建索引）
CREATE INDEX IF NOT EXISTS idx_test_execution_test_case_id ON tb_test_execution (test_case_id);
