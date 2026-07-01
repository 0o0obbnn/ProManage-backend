-- V2.0.15 — tb_test_plan（P0-2 测试域）
-- 测试计划，关联用例集合，状态机 planning→in_progress→completed/cancelled。
CREATE SEQUENCE IF NOT EXISTS tb_test_plan_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS tb_test_plan (
    id              bigint DEFAULT nextval('tb_test_plan_id_seq') NOT NULL PRIMARY KEY,
    project_id      bigint       NOT NULL,
    name            varchar(200) NOT NULL,
    description     text,
    status          integer      DEFAULT 0 NOT NULL,-- 0planning 1in_progress 2completed 3cancelled
    start_date      date,
    end_date        date,
    owner_id        bigint,
    test_case_ids   text,                           -- JSON 用例ID集合
    organization_id bigint DEFAULT 1,
    creator_id      bigint,
    updater_id      bigint,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version         bigint DEFAULT 1 NOT NULL,
    deleted         boolean DEFAULT false NOT NULL,
    deleted_by      bigint
);

CREATE INDEX idx_test_plan_project ON tb_test_plan(project_id);
