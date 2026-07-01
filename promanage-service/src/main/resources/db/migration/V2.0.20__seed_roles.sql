-- V2.0.20 — 规范角色种子（P0-6 / M1-01）
-- 权限矩阵 §2.1 权威 4 角色：SUPER_ADMIN / ORGANIZATION_ADMIN / PROJECT_ADMIN / PROJECT_MEMBER
-- 清除历史重复角色码（ROLE_QA/ROLE_TESTER 等），统一为规范 4 角色。
-- role_code 存无前缀码（UserServiceImpl 生成 authority 时自动加 ROLE_ 前缀）。
-- id 用显式值 1-4 保证 role_id 稳定，供 M1-02 角色权限映射引用。

-- 1. 规范化：将历史非规范角色码的用户重映射到 PROJECT_MEMBER（最低权限基线，符合最小权限）
--    仅在 tb_user_role 有数据时生效（baseline 无角色种子时为 no-op）。
INSERT INTO tb_user_role (user_id, role_id, create_time)
SELECT ur.user_id, 4, CURRENT_TIMESTAMP
FROM tb_user_role ur
JOIN tb_role r ON r.id = ur.role_id
WHERE r.role_code NOT IN ('SUPER_ADMIN', 'ORGANIZATION_ADMIN', 'PROJECT_ADMIN', 'PROJECT_MEMBER')
  AND NOT EXISTS (
      SELECT 1 FROM tb_user_role nur
      WHERE nur.user_id = ur.user_id AND nur.role_id = 4
  );

-- 2. 清理非规范角色（逻辑删除，保留 id 段不重用）
UPDATE tb_role SET deleted = TRUE, deleted_by = 0
WHERE role_code NOT IN ('SUPER_ADMIN', 'ORGANIZATION_ADMIN', 'PROJECT_ADMIN', 'PROJECT_MEMBER')
  AND deleted = FALSE;

-- 3. 插入 4 规范角色（INSERT WHERE NOT EXISTS 幂等）
INSERT INTO tb_role (id, role_name, role_code, description, sort, status, deleted, organization_id, version)
SELECT 1, '超级管理员', 'SUPER_ADMIN', '跨组织、系统配置，拥有全部权限码', 1, 0, FALSE, NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM tb_role WHERE id = 1);

INSERT INTO tb_role (id, role_name, role_code, description, sort, status, deleted, organization_id, version)
SELECT 2, '组织管理员', 'ORGANIZATION_ADMIN', '单组织及成员管理', 2, 0, FALSE, NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM tb_role WHERE id = 2);

INSERT INTO tb_role (id, role_name, role_code, description, sort, status, deleted, organization_id, version)
SELECT 3, '项目管理员', 'PROJECT_ADMIN', '单项目及成员管理，项目域权限码', 3, 0, FALSE, NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM tb_role WHERE id = 3);

INSERT INTO tb_role (id, role_name, role_code, description, sort, status, deleted, organization_id, version)
SELECT 4, '项目成员', 'PROJECT_MEMBER', '任务执行、文档编辑，业务读写权限码', 4, 0, FALSE, NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM tb_role WHERE id = 4);
