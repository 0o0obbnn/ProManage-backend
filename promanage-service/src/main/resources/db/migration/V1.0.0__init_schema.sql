-- ================================================================
-- ProManage Database Schema Initialization (Aligned with Java Code)
-- Version: 1.0.0
-- Description: Creates all core tables for ProManage system
-- Author: ProManage Team
-- Date: 2025-09-30 (Updated 2026-05-16)
-- ================================================================

-- ================================================================
-- Section 1: User Management Tables
-- ================================================================

-- User table
CREATE TABLE tb_user (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100) UNIQUE,
    phone VARCHAR(20),
    real_name VARCHAR(50),
    avatar VARCHAR(500),
    status INTEGER NOT NULL DEFAULT 1, -- 0-禁用 1-启用 2-锁定
    department_id BIGINT,
    organization_id BIGINT,
    position VARCHAR(100),
    last_login_time TIMESTAMP,
    last_login_ip VARCHAR(50),
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tb_user IS '用户表';
COMMENT ON COLUMN tb_user.status IS '状态: 0-禁用, 1-启用, 2-锁定';

-- Role table
CREATE TABLE tb_role (
    id BIGSERIAL PRIMARY KEY,
    role_name VARCHAR(50) NOT NULL,
    role_code VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(500),
    sort INTEGER NOT NULL DEFAULT 0,
    status INTEGER NOT NULL DEFAULT 0, -- 0-正常 1-禁用
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tb_role IS '角色表';

-- Permission table
CREATE TABLE tb_permission (
    id BIGSERIAL PRIMARY KEY,
    permission_name VARCHAR(100) NOT NULL,
    permission_code VARCHAR(100) NOT NULL UNIQUE,
    type VARCHAR(20) NOT NULL DEFAULT 'api', -- menu/button/api
    url VARCHAR(500),
    path VARCHAR(500),
    component VARCHAR(500),
    method VARCHAR(10),
    parent_id BIGINT NOT NULL DEFAULT 0,
    sort INTEGER NOT NULL DEFAULT 0,
    icon VARCHAR(100),
    status INTEGER NOT NULL DEFAULT 0, -- 0-正常 1-禁用
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tb_permission IS '权限表';

-- User-Role mapping table
CREATE TABLE tb_user_role (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, role_id)
);

-- Role-Permission mapping table
CREATE TABLE tb_role_permission (
    id BIGSERIAL PRIMARY KEY,
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (role_id, permission_id)
);

-- ================================================================
-- Section 3: Project Management Tables
-- ================================================================

-- Project table
CREATE TABLE tb_project (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(1000),
    status INTEGER NOT NULL DEFAULT 1, -- 1-进行中 2-已完成 3-已归档 4-已暂停
    owner_id BIGINT NOT NULL,
    organization_id BIGINT,
    start_date DATE,
    end_date DATE,
    priority INTEGER DEFAULT 2, -- 1-低 2-中 3-高 4-紧急
    progress INTEGER DEFAULT 0,
    tags VARCHAR(500),
    cover_image VARCHAR(500),
    icon VARCHAR(500),
    color VARCHAR(20),
    type VARCHAR(50), -- WEB, APP, SYSTEM, OTHER
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tb_project IS '项目表';

-- Project member table
CREATE TABLE tb_project_member (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    join_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status INTEGER NOT NULL DEFAULT 0, -- 0-正常 1-已退出
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (project_id, user_id)
);

-- ================================================================
-- Section 4: Document Management Tables
-- ================================================================

-- Document table
CREATE TABLE tb_document (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    content TEXT,
    content_type VARCHAR(20) DEFAULT 'markdown',
    summary VARCHAR(500),
    type VARCHAR(50) NOT NULL, -- PRD, Design, API, Test, Other
    status INTEGER NOT NULL DEFAULT 0, -- 0-草稿, 1-审核中, 2-已发布, 3-已归档
    category_id BIGINT,
    project_id BIGINT NOT NULL,
    folder_id BIGINT NOT NULL DEFAULT 0,
    file_url VARCHAR(500),
    file_size BIGINT,
    current_version VARCHAR(20) NOT NULL DEFAULT '1.0.0',
    view_count INTEGER NOT NULL DEFAULT 0,
    is_template BOOLEAN DEFAULT FALSE,
    priority INTEGER DEFAULT 2,
    reviewer_id BIGINT,
    published_at TIMESTAMP,
    archived_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT NOT NULL,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tb_document IS '文档表';

-- Document version table
CREATE TABLE tb_document_version (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    version_number VARCHAR(20) NOT NULL,
    title VARCHAR(200),
    content TEXT,
    content_type VARCHAR(20) DEFAULT 'markdown',
    change_log VARCHAR(1000),
    file_size BIGINT,
    file_url VARCHAR(500),
    content_hash VARCHAR(100),
    is_current BOOLEAN DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 1,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT NOT NULL,
    updater_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (document_id, version_number)
);

COMMENT ON TABLE tb_document_version IS '文档版本表';

-- ================================================================
-- Section 5: Create Indexes for Performance Optimization
-- ================================================================

CREATE INDEX idx_user_username ON tb_user(username) WHERE deleted = FALSE;
CREATE INDEX idx_user_email ON tb_user(email) WHERE deleted = FALSE AND email IS NOT NULL;
CREATE INDEX idx_user_status ON tb_user(status) WHERE deleted = FALSE;
CREATE INDEX idx_user_created_at ON tb_user(created_at DESC);

CREATE INDEX idx_role_code ON tb_role(role_code) WHERE deleted = FALSE;
CREATE INDEX idx_role_status ON tb_role(status) WHERE deleted = FALSE;

CREATE INDEX idx_permission_code ON tb_permission(permission_code) WHERE deleted = FALSE;
CREATE INDEX idx_permission_parent_id ON tb_permission(parent_id) WHERE deleted = FALSE;
CREATE INDEX idx_permission_type ON tb_permission(type) WHERE deleted = FALSE;

CREATE INDEX idx_user_role_user_id ON tb_user_role(user_id);
CREATE INDEX idx_user_role_role_id ON tb_user_role(role_id);

CREATE INDEX idx_role_permission_role_id ON tb_role_permission(role_id);
CREATE INDEX idx_role_permission_permission_id ON tb_role_permission(permission_id);

CREATE INDEX idx_project_code ON tb_project(code) WHERE deleted = FALSE;
CREATE INDEX idx_project_owner_id ON tb_project(owner_id) WHERE deleted = FALSE;
CREATE INDEX idx_project_status ON tb_project(status) WHERE deleted = FALSE;
CREATE INDEX idx_project_created_at ON tb_project(created_at DESC);

CREATE INDEX idx_project_member_project_id ON tb_project_member(project_id) WHERE deleted = FALSE;
CREATE INDEX idx_project_member_user_id ON tb_project_member(user_id) WHERE deleted = FALSE;

CREATE INDEX idx_document_title ON tb_document(title) WHERE deleted = FALSE;
CREATE INDEX idx_document_project_id ON tb_document(project_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_status ON tb_document(status) WHERE deleted = FALSE;
CREATE INDEX idx_document_created_at ON tb_document(created_at DESC);

CREATE INDEX idx_doc_ver_document_id ON tb_document_version(document_id) WHERE deleted = FALSE;

-- ================================================================
-- Section 6: Add Foreign Key Constraints
-- ================================================================

ALTER TABLE tb_user_role ADD CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;
ALTER TABLE tb_user_role ADD CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES tb_role(id) ON DELETE CASCADE;

ALTER TABLE tb_role_permission ADD CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES tb_role(id) ON DELETE CASCADE;
ALTER TABLE tb_role_permission ADD CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES tb_permission(id) ON DELETE CASCADE;

ALTER TABLE tb_project ADD CONSTRAINT fk_project_owner FOREIGN KEY (owner_id) REFERENCES tb_user(id);

ALTER TABLE tb_project_member ADD CONSTRAINT fk_project_member_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
ALTER TABLE tb_project_member ADD CONSTRAINT fk_project_member_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;

ALTER TABLE tb_document ADD CONSTRAINT fk_document_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
ALTER TABLE tb_document ADD CONSTRAINT fk_document_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id);

ALTER TABLE tb_document_version ADD CONSTRAINT fk_document_version_document FOREIGN KEY (document_id) REFERENCES tb_document(id) ON DELETE CASCADE;
ALTER TABLE tb_document_version ADD CONSTRAINT fk_document_version_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id);

-- ================================================================
-- Section 7: Create Update Trigger for updated_at
-- ================================================================

CREATE OR REPLACE FUNCTION update_modified_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER update_user_modtime BEFORE UPDATE ON tb_user FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_role_modtime BEFORE UPDATE ON tb_role FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_permission_modtime BEFORE UPDATE ON tb_permission FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_user_role_modtime BEFORE UPDATE ON tb_user_role FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_role_per_modtime BEFORE UPDATE ON tb_role_permission FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_project_modtime BEFORE UPDATE ON tb_project FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_project_member_modtime BEFORE UPDATE ON tb_project_member FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_document_modtime BEFORE UPDATE ON tb_document FOR EACH ROW EXECUTE FUNCTION update_modified_column();
CREATE TRIGGER update_document_version_modtime BEFORE UPDATE ON tb_document_version FOR EACH ROW EXECUTE FUNCTION update_modified_column();
