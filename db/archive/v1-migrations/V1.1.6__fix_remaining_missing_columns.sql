-- V1.1.6: 修复 tb_test_case 和 tb_task 表剩余的缺失列

-- 1. 为 tb_test_case 添加 updater_id
ALTER TABLE tb_test_case
    ADD COLUMN IF NOT EXISTS updater_id BIGINT;

-- 2. 为 tb_task 添加 completed_date
ALTER TABLE tb_task
    ADD COLUMN IF NOT EXISTS completed_date DATE;
