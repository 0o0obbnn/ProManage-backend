-- V2.0.24: 变更请求补充 rollback_plan / test_strategy 字段
-- 消除前端 ChangeFormModal 收集但后端静默丢弃的孤立字段。
-- 注：impact_analysis、change_type 两列在 V2.0.0 baseline 中已存在，无需重复添加。
ALTER TABLE tb_change_request ADD COLUMN rollback_plan text NULL COMMENT '回滚计划';
ALTER TABLE tb_change_request ADD COLUMN test_strategy text NULL COMMENT '测试策略';
