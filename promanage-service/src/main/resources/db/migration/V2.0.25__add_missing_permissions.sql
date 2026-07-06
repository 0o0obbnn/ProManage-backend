-- V2.0.25 — 补齐缺失权限码 + 角色权限映射
-- 问题：前端引用了 17 个后端不存在的权限码，导致普通用户看不到操作按钮/路由不可达
-- 策略：补齐 task/document/role/policy/audit/test/project:view 域权限码，形成 RBAC+ABAC 混合模型
-- 参照：V2.0.21__seed_permissions.sql 的幂等 INSERT WHERE NOT EXISTS 模式

-- ============ 1. 补齐 task 域（4 个）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 141, '查看任务', 'task:view', 'api', 41, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'task:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 142, '创建任务', 'task:create', 'api', 42, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'task:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 143, '更新任务', 'task:update', 'api', 43, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'task:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 144, '删除任务', 'task:delete', 'api', 44, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'task:delete');

-- ============ 2. 补齐 document 域（4 个）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 151, '查看文档', 'document:view', 'api', 51, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'document:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 152, '创建文档', 'document:create', 'api', 52, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'document:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 153, '更新文档', 'document:update', 'api', 53, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'document:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 154, '删除文档', 'document:delete', 'api', 54, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'document:delete');

-- ============ 3. 补齐 project:view（前端路由守卫引用但缺失）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 134, '查看项目', 'project:view', 'api', 34, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'project:view');

-- ============ 4. 补齐 role 域（前端角色管理引用）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 161, '查看角色', 'role:view', 'api', 61, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'role:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 162, '更新角色', 'role:update', 'api', 62, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'role:update');

-- ============ 5. 补齐 policy 域（前端策略管理引用）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 171, '查看策略', 'policy:view', 'api', 71, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'policy:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 172, '更新策略', 'policy:update', 'api', 72, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'policy:update');

-- ============ 6. 补齐 audit:view（前端审计日志引用）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 181, '查看审计日志', 'audit:view', 'api', 81, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'audit:view');

-- ============ 7. 补齐 test:view（前端测试管理路由守卫引用，后端只有 testcase:view）============
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 191, '查看测试', 'test:view', 'api', 91, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'test:view');

-- ============ 8. 角色权限映射 ============
-- PROJECT_MEMBER(role_id=4)：补 task:*/document:*/project:view/test:view
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 4, p.id FROM tb_permission p WHERE p.permission_code IN (
    'task:view','task:create','task:update','task:delete',
    'document:view','document:create','document:update','document:delete',
    'project:view','test:view'
)
AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 4 AND rp.permission_id = p.id
);

-- PROJECT_ADMIN(role_id=3)：继承 MEMBER + 补 role:*/policy:*/audit:view
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 3, p.id FROM tb_permission p WHERE p.permission_code IN (
    'role:view','role:update','policy:view','policy:update','audit:view'
)
AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 3 AND rp.permission_id = p.id
);
-- PROJECT_ADMIN 继承 PROJECT_MEMBER 全部新增权限
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 3, rp.permission_id FROM tb_role_permission rp
WHERE rp.role_id = 4
  AND rp.permission_id IN (SELECT id FROM tb_permission WHERE permission_code IN (
      'task:view','task:create','task:update','task:delete',
      'document:view','document:create','document:update','document:delete',
      'project:view','test:view'
  ))
  AND NOT EXISTS (SELECT 1 FROM tb_role_permission r3 WHERE r3.role_id = 3 AND r3.permission_id = rp.permission_id);

-- ORGANIZATION_ADMIN(role_id=2)：继承 PROJECT_ADMIN（自动获得全部新增权限）
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 2, rp.permission_id FROM tb_role_permission rp
WHERE rp.role_id = 3
  AND NOT EXISTS (SELECT 1 FROM tb_role_permission r2 WHERE r2.role_id = 2 AND r2.permission_id = rp.permission_id);

-- SUPER_ADMIN(role_id=1)：全部权限（含新增 13 个）
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 1, p.id FROM tb_permission p
WHERE NOT EXISTS (SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);
