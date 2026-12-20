-- V2.0.23 — 审计/策略权限码种子（M2-01b）
-- 补齐审计日志与安全策略管理端点所需的权限码：
--   audit:view（查看审计日志）
--   policy:view（查看安全策略）
--   policy:manage（管理安全策略）
-- 角色继承：SUPER_ADMIN ⊇ ORGANIZATION_ADMIN ⊇ PROJECT_ADMIN ⊇ PROJECT_MEMBER
-- 审计/策略为组织级配置，仅 SUPER_ADMIN + ORGANIZATION_ADMIN 可访问（不对项目级角色授权）。
-- 权限码 id 用显式值（181+ 起紧接 V2.0.21 的 171/172，留 173-180 作缓冲），保证映射稳定。

-- ============ 1. tb_permission（3 个） ============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 181, '查看审计日志', 'audit:view', 'api', 81, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'audit:view');

INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 182, '查看安全策略', 'policy:view', 'api', 82, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'policy:view');

INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 183, '管理安全策略', 'policy:manage', 'api', 83, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'policy:manage');

-- ============ 2. tb_role_permission 映射 ============
-- ORGANIZATION_ADMIN(role_id=2)：组织级配置，查看审计 + 查看/管理策略
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 2, p.id FROM tb_permission p WHERE p.permission_code IN (
    'audit:view','policy:view','policy:manage'
) AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 2 AND rp.permission_id = p.id
);

-- SUPER_ADMIN(role_id=1)：拥有全部权限（与 V2.0.21 末尾 catch-all 一致的兜底，幂等）
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 1, p.id FROM tb_permission p
WHERE NOT EXISTS (SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);
