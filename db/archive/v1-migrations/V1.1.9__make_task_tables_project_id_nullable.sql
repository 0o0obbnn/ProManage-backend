-- V1.1.9: 将 tb_task_activity, tb_task_attachment, tb_task_check_item 的 project_id 列改为可空，以适配业务代码的插入逻辑

ALTER TABLE tb_task_activity ALTER COLUMN project_id DROP NOT NULL;
ALTER TABLE tb_task_attachment ALTER COLUMN project_id DROP NOT NULL;
ALTER TABLE tb_task_check_item ALTER COLUMN project_id DROP NOT NULL;
