-- V2.0.33 — 开放平台（Webhook + API Token）
-- 新增两张开放平台表与 4 个权限码，参照 V2.0.16 表结构风格与 V2.0.21/25 权限码幂等 seed 模式。

-- =============================================================
-- 1. tb_webhook — 出站 Webhook 配置（组织级）
-- =============================================================
CREATE SEQUENCE IF NOT EXISTS tb_webhook_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_webhook (
    id                bigint DEFAULT nextval('tb_webhook_id_seq') NOT NULL PRIMARY KEY,
    organization_id   bigint       NOT NULL,
    name              varchar(100) NOT NULL,                    -- 展示名
    url               varchar(500) NOT NULL,                    -- 回调地址（https 强约束由服务层校验）
    secret            varchar(128),                             -- HMAC-SHA256 签名密钥（可空=不签名）
    events            varchar(500) NOT NULL DEFAULT '*',        -- 订阅事件类型，逗号分隔（'*'=全部）
    status            integer      DEFAULT 0 NOT NULL,          -- 0启用 1停用
    last_delivery_at  timestamp,                                -- 最近一次投递时间
    last_delivery_ok  boolean,                                  -- 最近一次投递是否成功
    creator_id        bigint,
    updater_id        bigint,
    create_time       timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time       timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version           bigint DEFAULT 1 NOT NULL,
    deleted           boolean DEFAULT false NOT NULL,
    deleted_by        bigint
);

CREATE INDEX IF NOT EXISTS idx_webhook_org ON tb_webhook(organization_id, status);

-- =============================================================
-- 2. tb_api_token — 开放平台 API Token（组织级，按用户签发）
--    明文只在签发响应中返回一次；库存 token_prefix（展示用前 8 位）+ token_hash（SHA-256）
-- =============================================================
CREATE SEQUENCE IF NOT EXISTS tb_api_token_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_api_token (
    id               bigint DEFAULT nextval('tb_api_token_id_seq') NOT NULL PRIMARY KEY,
    organization_id  bigint       NOT NULL,
    user_id          bigint       NOT NULL,                    -- 签发人
    name             varchar(100) NOT NULL,                    -- 展示名
    token_prefix     varchar(16)  NOT NULL,                    -- 明文前 8 位（pmp_ 前缀），列表展示用
    token_hash       varchar(64)  NOT NULL,                    -- SHA-256 hex，唯一
    scopes           varchar(500) NOT NULL DEFAULT 'read',     -- 权限范围，逗号分隔（read/write）
    status           integer      DEFAULT 0 NOT NULL,          -- 0有效 1已吊销
    expires_at       timestamp,                                -- 过期时间（空=不过期）
    last_used_at     timestamp,                                -- 最近一次使用时间
    creator_id       bigint,
    updater_id       bigint,
    create_time      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version          bigint DEFAULT 1 NOT NULL,
    deleted          boolean DEFAULT false NOT NULL,
    deleted_by       bigint
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_api_token_hash ON tb_api_token(token_hash);
CREATE INDEX IF NOT EXISTS idx_api_token_org ON tb_api_token(organization_id, status);

-- =============================================================
-- 3. 权限码（id 从 201 起，避开既有 191 段；幂等 INSERT WHERE NOT EXISTS）
-- =============================================================
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 201, '查看Webhook', 'webhook:view', 'api', 95, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'webhook:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 202, '管理Webhook', 'webhook:manage', 'api', 96, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'webhook:manage');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 203, '查看API Token', 'token:view', 'api', 97, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'token:view');
INSERT INTO tb_permission (id, permission_name, permission_code, type, sort, parent_id, status, deleted)
SELECT 204, '管理API Token', 'token:manage', 'api', 98, 0, 0, FALSE
WHERE NOT EXISTS (SELECT 1 FROM tb_permission WHERE permission_code = 'token:manage');

-- 角色权限映射：开放平台为组织级能力，授予 ORGANIZATION_ADMIN(2) 与 SUPER_ADMIN(1)
INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 2, p.id FROM tb_permission p WHERE p.permission_code IN ('webhook:view','webhook:manage','token:view','token:manage')
AND NOT EXISTS (SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 2 AND rp.permission_id = p.id);

INSERT INTO tb_role_permission (role_id, permission_id)
SELECT 1, p.id FROM tb_permission p WHERE p.permission_code IN ('webhook:view','webhook:manage','token:view','token:manage')
AND NOT EXISTS (SELECT 1 FROM tb_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);
