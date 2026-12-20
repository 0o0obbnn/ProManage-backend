-- V1.1.8: 创建 tb_task_activity、tb_task_attachment、tb_task_check_item 和 tb_task_time_tracking 表

-- 1. 创建 tb_task_activity 表
CREATE TABLE IF NOT EXISTS tb_task_activity (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    project_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    activity_type VARCHAR(50) NOT NULL,
    content TEXT,
    old_value TEXT,
    new_value TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    
    CONSTRAINT fk_task_activity_task
        FOREIGN KEY(task_id)
        REFERENCES tb_task(id)
        ON DELETE CASCADE,
        
    CONSTRAINT fk_task_activity_project
        FOREIGN KEY(project_id)
        REFERENCES tb_project(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_task_activity_task_id ON tb_task_activity(task_id) WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_task_activity_created_at ON tb_task_activity(created_at DESC);

-- 2. 创建 tb_task_attachment 表
CREATE TABLE IF NOT EXISTS tb_task_attachment (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    project_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_size BIGINT,
    mime_type VARCHAR(100),
    uploader_id BIGINT,
    is_image BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    
    CONSTRAINT fk_task_attachment_task
        FOREIGN KEY(task_id)
        REFERENCES tb_task(id)
        ON DELETE CASCADE,
        
    CONSTRAINT fk_task_attachment_project
        FOREIGN KEY(project_id)
        REFERENCES tb_project(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_task_attachment_task_id ON tb_task_attachment(task_id) WHERE deleted = FALSE;

-- 3. 创建 tb_task_check_item 表
CREATE TABLE IF NOT EXISTS tb_task_check_item (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    project_id BIGINT NOT NULL,
    content VARCHAR(500) NOT NULL,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_by_id BIGINT,
    completed_time TIMESTAMP,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    
    CONSTRAINT fk_task_check_item_task
        FOREIGN KEY(task_id)
        REFERENCES tb_task(id)
        ON DELETE CASCADE,
        
    CONSTRAINT fk_task_check_item_project
        FOREIGN KEY(project_id)
        REFERENCES tb_project(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_task_check_item_task_id ON tb_task_check_item(task_id) WHERE deleted = FALSE;

-- 4. 创建 tb_task_time_tracking 表
CREATE TABLE IF NOT EXISTS tb_task_time_tracking (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    estimated_hours DECIMAL(10,2),
    actual_hours DECIMAL(10,2),
    work_date DATE,
    work_description TEXT,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    status INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    creator_id BIGINT,
    updater_id BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    
    CONSTRAINT fk_task_time_tracking_task
        FOREIGN KEY(task_id)
        REFERENCES tb_task(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_task_time_tracking_task_id ON tb_task_time_tracking(task_id) WHERE deleted = FALSE;
