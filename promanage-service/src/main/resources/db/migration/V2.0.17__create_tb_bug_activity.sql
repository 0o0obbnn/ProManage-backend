-- V2.0.17 — tb_bug_activity（P0-2 测试域，缺陷状态历史）
-- 只追加的事件日志：状态变更/评论/指派记录。不含 deleted/version（事件不删不改）。
CREATE SEQUENCE IF NOT EXISTS tb_bug_activity_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_bug_activity (
    id               bigint DEFAULT nextval('tb_bug_activity_id_seq') NOT NULL PRIMARY KEY,
    bug_id           bigint       NOT NULL,
    action           varchar(64)  NOT NULL,          -- STATUS_CHANGE/COMMENT/ASSIGN
    from_value       varchar(64),
    to_value         varchar(64),
    comment          text,
    actor_id         bigint,
    organization_id  bigint DEFAULT 1,
    created_at       timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX idx_bug_activity_bug ON tb_bug_activity(bug_id);
