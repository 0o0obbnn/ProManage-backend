-- ================================================================
-- ProManage Database Migration V1.0.12
-- Description: Create content follow table for explicit project/document subscriptions
-- Author: ProManage Team
-- Date: 2025-10-15
-- ================================================================

CREATE TABLE tb_content_follow (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    creator_id BIGINT,
    updater_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_content_follow_user
        FOREIGN KEY(user_id)
        REFERENCES tb_user(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_content_follow_target_type
        CHECK (target_type IN ('PROJECT', 'DOCUMENT'))
);

COMMENT ON TABLE tb_content_follow IS '内容关注表 - 用户显式关注项目或文档的记录';
COMMENT ON COLUMN tb_content_follow.id IS '主键ID';
COMMENT ON COLUMN tb_content_follow.user_id IS '关注用户ID';
COMMENT ON COLUMN tb_content_follow.target_type IS '关注目标类型: PROJECT/DOCUMENT';
COMMENT ON COLUMN tb_content_follow.target_id IS '关注目标ID';
COMMENT ON COLUMN tb_content_follow.creator_id IS '创建人ID';
COMMENT ON COLUMN tb_content_follow.updater_id IS '更新人ID';
COMMENT ON COLUMN tb_content_follow.deleted IS '逻辑删除标志';
COMMENT ON COLUMN tb_content_follow.deleted_by IS '删除人ID';
COMMENT ON COLUMN tb_content_follow.version IS '乐观锁版本号';
COMMENT ON COLUMN tb_content_follow.create_time IS '创建时间';
COMMENT ON COLUMN tb_content_follow.update_time IS '更新时间';

-- Indexes for content follow table
CREATE INDEX idx_content_follow_user_id ON tb_content_follow(user_id) WHERE deleted = FALSE;
CREATE INDEX idx_content_follow_target ON tb_content_follow(target_type, target_id) WHERE deleted = FALSE;
CREATE INDEX idx_content_follow_user_target ON tb_content_follow(user_id, target_type, target_id) WHERE deleted = FALSE;
CREATE INDEX idx_content_follow_create_time ON tb_content_follow(create_time DESC);

-- Unique constraint: a user can only follow a specific target once
CREATE UNIQUE INDEX uq_content_follow_user_target
    ON tb_content_follow(user_id, target_type, target_id)
    WHERE deleted = FALSE;

-- Trigger for auto-updating update_time
CREATE TRIGGER update_content_follow_modtime
    BEFORE UPDATE ON tb_content_follow
    FOR EACH ROW EXECUTE FUNCTION update_modified_column();

-- ================================================================
-- Migration Complete
-- ================================================================
