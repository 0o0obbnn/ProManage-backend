-- 文档编辑会话表
-- 支持在线编辑的锁管理、心跳检测、冲突检测和协作状态
CREATE TABLE IF NOT EXISTS tb_document_edit_sessions (
    id                  BIGSERIAL PRIMARY KEY,
    session_id          VARCHAR(64)  NOT NULL UNIQUE,
    document_id         BIGINT       NOT NULL,
    project_id          BIGINT       NOT NULL,
    editor_id           BIGINT       NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    base_version        BIGINT       NOT NULL DEFAULT 1,
    current_version     BIGINT       NOT NULL DEFAULT 1,
    has_conflict        BOOLEAN      NOT NULL DEFAULT FALSE,
    last_heartbeat_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at            TIMESTAMP    NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted             BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_by          BIGINT       NULL,
    creator_id          BIGINT       NULL,
    updater_id          BIGINT       NULL,
    version             BIGINT       NOT NULL DEFAULT 1
);

COMMENT ON TABLE tb_document_edit_sessions IS '文档编辑会话表';
COMMENT ON COLUMN tb_document_edit_sessions.session_id IS '会话唯一标识符（UUID）';
COMMENT ON COLUMN tb_document_edit_sessions.document_id IS '关联文档ID';
COMMENT ON COLUMN tb_document_edit_sessions.project_id IS '所属项目ID';
COMMENT ON COLUMN tb_document_edit_sessions.editor_id IS '编辑者用户ID';
COMMENT ON COLUMN tb_document_edit_sessions.status IS '会话状态：ACTIVE/EXPIRED/CLOSED';
COMMENT ON COLUMN tb_document_edit_sessions.base_version IS '会话开始时文档版本号（乐观锁）';
COMMENT ON COLUMN tb_document_edit_sessions.current_version IS '当前文档版本号';
COMMENT ON COLUMN tb_document_edit_sessions.has_conflict IS '是否存在版本冲突';
COMMENT ON COLUMN tb_document_edit_sessions.last_heartbeat_at IS '最后心跳时间';
COMMENT ON COLUMN tb_document_edit_sessions.started_at IS '会话开始时间';
COMMENT ON COLUMN tb_document_edit_sessions.ended_at IS '会话结束时间';

-- 索引：按文档ID和状态查询活跃会话
CREATE INDEX IF NOT EXISTS idx_edit_sessions_document_status
    ON tb_document_edit_sessions (document_id, status)
    WHERE deleted = FALSE;

-- 索引：按会话ID查询
CREATE INDEX IF NOT EXISTS idx_edit_sessions_session_id
    ON tb_document_edit_sessions (session_id)
    WHERE deleted = FALSE;

-- 索引：按编辑者ID查询
CREATE INDEX IF NOT EXISTS idx_edit_sessions_editor
    ON tb_document_edit_sessions (editor_id, status)
    WHERE deleted = FALSE;

-- 索引：按最后心跳时间查询（用于清理过期会话）
CREATE INDEX IF NOT EXISTS idx_edit_sessions_heartbeat
    ON tb_document_edit_sessions (last_heartbeat_at)
    WHERE deleted = FALSE AND status = 'ACTIVE';
