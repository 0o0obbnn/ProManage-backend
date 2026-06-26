CREATE TABLE IF NOT EXISTS tb_folder_shares (
    id BIGSERIAL PRIMARY KEY,
    folder_id BIGINT NOT NULL,
    shared_by BIGINT NOT NULL,
    shared_with_user_id BIGINT,
    share_token VARCHAR(64) UNIQUE,
    permission_level VARCHAR(20) NOT NULL DEFAULT 'READ',
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_folder_shares_folder FOREIGN KEY (folder_id) REFERENCES tb_document_folders(id) ON DELETE CASCADE,
    CONSTRAINT fk_folder_shares_shared_by FOREIGN KEY (shared_by) REFERENCES users(id),
    CONSTRAINT fk_folder_shares_shared_with FOREIGN KEY (shared_with_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_folder_shares_folder ON tb_folder_shares(folder_id);
CREATE INDEX idx_folder_shares_token ON tb_folder_shares(share_token);
CREATE INDEX idx_folder_shares_user ON tb_folder_shares(shared_with_user_id);

COMMENT ON TABLE tb_folder_shares IS '文件夹分享记录';
COMMENT ON COLUMN tb_folder_shares.folder_id IS '文件夹ID';
COMMENT ON COLUMN tb_folder_shares.shared_by IS '分享人ID';
COMMENT ON COLUMN tb_folder_shares.shared_with_user_id IS '分享目标用户ID（内部用户分享）';
COMMENT ON COLUMN tb_folder_shares.share_token IS '外部分享令牌（外部链接分享）';
COMMENT ON COLUMN tb_folder_shares.permission_level IS '权限级别: READ, WRITE, ADMIN';
COMMENT ON COLUMN tb_folder_shares.expires_at IS '过期时间（NULL表示永不过期）';
