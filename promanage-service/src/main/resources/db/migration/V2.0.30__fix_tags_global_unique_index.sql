-- V2.0.28 — 修复 tags 表全局标签唯一性索引（PR-2 评审 I1）
-- 背景：V2.0.27 创建的 uk_tags_project_name(project_id, name) 对 project_id IS NULL 的全局标签
--   不生效（SQL NULL != NULL），导致全局标签可重复创建、findByName LIMIT 1 返回不确定结果。
-- 本迁移：为全局标签（project_id IS NULL）补一个部分唯一索引，确保全局标签名唯一。

CREATE UNIQUE INDEX IF NOT EXISTS uk_tags_global_name
    ON tags (name)
    WHERE (deleted = false AND project_id IS NULL);

-- 注：项目级标签的唯一性已由 V2.0.27 的 uk_tags_project_name(project_id, name) 保障。
