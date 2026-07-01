-- V2.0.16 — tb_bug（P0-2 测试域）
-- 缺陷记录，状态机 0OPEN→1IN_PROGRESS→2RESOLVED→3CLOSED(可4REOPENED)。
CREATE SEQUENCE IF NOT EXISTS tb_bug_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_bug (
    id               bigint DEFAULT nextval('tb_bug_id_seq') NOT NULL PRIMARY KEY,
    project_id       bigint       NOT NULL,
    title            varchar(200) NOT NULL,
    description      text,
    steps_to_reproduce text,
    expected_result  text,
    actual_result    text,
    severity         integer      DEFAULT 2 NOT NULL,-- 1低 2中 3高 4严重
    priority         integer      DEFAULT 2 NOT NULL,
    status           integer      DEFAULT 0 NOT NULL,-- 0OPEN 1IN_PROGRESS 2RESOLVED 3CLOSED 4REOPENED
    test_case_id     bigint,                          -- 来源用例
    test_execution_id bigint,                         -- 来源执行
    assignee_id      bigint,
    reporter_id      bigint,
    organization_id  bigint DEFAULT 1,
    creator_id       bigint,
    updater_id       bigint,
    created_at       timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at       timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version          bigint DEFAULT 1 NOT NULL,
    deleted          boolean DEFAULT false NOT NULL,
    deleted_by       bigint
);

CREATE INDEX idx_bug_project ON tb_bug(project_id, status);
CREATE INDEX idx_bug_testcase ON tb_bug(test_case_id);
