-- V2.0.21 — 权限码全集 + 角色权限映射种子（P0-6 / M1-02）
-- 权限码注册表 §二全集（34 个），角色继承：SUPER_ADMIN ⊇ ORGANIZATION_ADMIN ⊇ PROJECT_ADMIN ⊇ PROJECT_MEMBER
-- 权限码 id 用显式值（100+ 起避免与未来手填冲突），保证 role_permission 映射稳定。

-- ============ 1. tb_permission 全集（34 个） ============
-- 用户域 user（7）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 101, '用户列表', 'user:list', 'api', 1, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:list');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 102, '查看用户', 'user:view', 'api', 2, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 103, '创建用户', 'user:create', 'api', 3, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 104, '更新用户', 'user:update', 'api', 4, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 105, '删除用户', 'user:delete', 'api', 5, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:delete');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 106, '重置密码', 'user:reset-password', 'api', 6, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:reset-password');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 107, '分配角色', 'user:assign-role', 'api', 7, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'user:assign-role');

-- 权限域 permission（5）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 111, '查看权限/角色', 'permission:view', 'api', 11, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'permission:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 112, '创建权限', 'permission:create', 'api', 12, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'permission:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 113, '编辑权限', 'permission:edit', 'api', 13, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'permission:edit');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 114, '删除权限', 'permission:delete', 'api', 14, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'permission:delete');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 115, '角色授权', 'permission:assign', 'api', 15, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'permission:assign');

-- 组织域 org（4）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 121, '查看组织', 'org:view', 'api', 21, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'org:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 122, '创建组织', 'org:create', 'api', 22, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'org:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 123, '更新组织', 'org:update', 'api', 23, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'org:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 124, '删除组织', 'org:delete', 'api', 24, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'org:delete');

-- 项目域 project（3）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 131, '创建项目', 'project:create', 'api', 31, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'project:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 132, '更新项目', 'project:update', 'api', 32, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'project:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 133, '删除项目', 'project:delete', 'api', 33, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'project:delete');

-- 变更域 change（4）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 141, '查看变更', 'change:view', 'api', 41, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'change:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 142, '创建变更', 'change:create', 'api', 42, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'change:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 143, '更新变更', 'change:update', 'api', 43, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'change:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 144, '审批变更', 'change:approve', 'api', 44, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'change:approve');

-- 测试域 testcase（5）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 151, '查看用例', 'testcase:view', 'api', 51, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'testcase:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 152, '创建用例', 'testcase:create', 'api', 52, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'testcase:create');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 153, '更新用例', 'testcase:update', 'api', 53, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'testcase:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 154, '删除用例', 'testcase:delete', 'api', 54, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'testcase:delete');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 155, '执行用例', 'testcase:execute', 'api', 55, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'testcase:execute');

-- 通知域 notification（4）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 161, '查看通知', 'notification:view', 'api', 61, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'notification:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 162, '更新通知', 'notification:update', 'api', 62, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'notification:update');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 163, '删除通知', 'notification:delete', 'api', 63, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'notification:delete');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 164, '发送通知', 'notification:send', 'api', 64, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'notification:send');

-- 标签/搜索域（2）
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 171, '查看标签', 'tag:view', 'api', 71, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'tag:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 172, '搜索', 'search:read', 'api', 72, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'search:read');

-- ============ 2. tb_role_permission 映射（继承层级） ============
-- PROJECT_MEMBER(role_id=4)：业务读写基线
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 4, p.id FROM tb_permission p WHERE p.permission_code IN (
    'change:view','change:create','change:update',
    'testcase:view','testcase:create','testcase:update','testcase:delete','testcase:execute',
    'notification:view','notification:update','notification:delete',
    'tag:view','search:read'
) AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 4 AND rp.permission_id = p.id
);

-- PROJECT_ADMIN(role_id=3)：⊇ MEMBER + 项目管理 + 审批 + 发送通知
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 3, p.id FROM tb_permission p WHERE p.permission_code IN (
    'project:update','project:delete','project:create',
    'change:approve','notification:send'
) AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 3 AND rp.permission_id = p.id
);
-- PROJECT_ADMIN 继承 PROJECT_MEMBER 全部权限
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 3, rp.permission_id FROM tb_role_permission rp
WHERE rp.role_id = 4
  AND NOT EXISTS (SELECT 1 FROM tb_role_permission r3 WHERE r3.role_id = 3 AND r3.permission_id = rp.permission_id);

-- ORGANIZATION_ADMIN(role_id=2)：⊇ PROJECT_ADMIN + 用户/组织管理
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 2, p.id FROM tb_permission p WHERE p.permission_code IN (
    'user:list','user:view','user:create','user:update','user:reset-password','user:assign-role',
    'org:view','org:update'
) AND NOT EXISTS (
    SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 2 AND rp.permission_id = p.id
);
-- ORGANIZATION_ADMIN 继承 PROJECT_ADMIN 全部权限
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 2, rp.permission_id FROM tb_role_permission rp
WHERE rp.role_id = 3
  AND NOT EXISTS (SELECT 1 FROM tb_role_permission r2 WHERE r2.role_id = 2 AND r2.permission_id = rp.permission_id);

-- SUPER_ADMIN(role_id=1)：⊇ ORGANIZATION_ADMIN + 全部权限（含 user:delete/org:create/delete/permission:*）
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 1, p.id FROM tb_permission p
WHERE NOT EXISTS (SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);
