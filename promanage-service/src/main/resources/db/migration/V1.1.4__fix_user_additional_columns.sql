-- V1.1.4: 补齐 tb_user 表中缺失的 department_id, position, preferences 字段
ALTER TABLE tb_user 
    ADD COLUMN IF NOT EXISTS department_id BIGINT,
    ADD COLUMN IF NOT EXISTS position VARCHAR(100),
    ADD COLUMN IF NOT EXISTS preferences VARCHAR(2000);
