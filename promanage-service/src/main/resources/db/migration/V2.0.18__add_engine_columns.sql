-- V2.0.18 — 测试表前瞻字段 ALTER（ADR0008 预留）
-- 为未来可插拔执行引擎（ADR0008）在测试域表预留前瞻字段：
--   engine_type   执行引擎类型（MANUAL / API(Karate) / UI(playwright) / DATA(DataForge) / OCR(AegisOCR)）
--   source        来源（HUMAN / AI）
--   review_status 审核态（DRAFT / PENDING / APPROVED）
--   result_json   结构化执行结果 JSON（状态 + artifacts 描述）
--   artifact_ref  artifacts 引用（截图/日志/trace/OCR 文本，JSON）
-- 治理期仅建字段不接引擎。所有新列均带安全默认值，保证旧数据语义不变
-- （旧用例均为人工编写、已审核；旧执行均为人工、已通过）。
-- H2 兼容：使用 ALTER TABLE ... ADD COLUMN IF NOT EXISTS，无 ::regclass / jsonb / public. 前缀。

-- tb_test_execution：执行记录增列（ADR0008 前瞻字段）
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS engine_type    varchar(32) DEFAULT 'MANUAL';
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS source         varchar(16) DEFAULT 'HUMAN';    -- HUMAN/AI
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS review_status  varchar(16) DEFAULT 'APPROVED'; -- DRAFT/PENDING/APPROVED
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS result_json    text;
ALTER TABLE tb_test_execution ADD COLUMN IF NOT EXISTS artifact_ref   text;                          -- JSON: 截图/日志/trace/OCR

-- tb_test_case：用例来源/审核态/引擎类型（支撑 AI 生成用例待审）
ALTER TABLE tb_test_case ADD COLUMN IF NOT EXISTS source        varchar(16) DEFAULT 'HUMAN';    -- HUMAN/AI
ALTER TABLE tb_test_case ADD COLUMN IF NOT EXISTS review_status varchar(16) DEFAULT 'APPROVED'; -- DRAFT/PENDING/APPROVED
ALTER TABLE tb_test_case ADD COLUMN IF NOT EXISTS engine_type   varchar(32) DEFAULT 'MANUAL';
