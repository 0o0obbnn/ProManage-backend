-- Workspace personalized cards persistence
ALTER TABLE tb_user
    ADD COLUMN IF NOT EXISTS preferences JSONB;

COMMENT ON COLUMN tb_user.preferences IS '用户偏好设置(JSON)，含工作空间卡片排序等';
