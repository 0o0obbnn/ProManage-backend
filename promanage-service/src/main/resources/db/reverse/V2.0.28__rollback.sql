-- V2.0.28__rollback.sql

DROP TABLE IF EXISTS tb_llm_quota CASCADE;
DROP TABLE IF EXISTS tb_llm_call_log CASCADE;
DROP TABLE IF EXISTS tb_ai_feedback CASCADE;
DROP TABLE IF EXISTS tb_ai_thread_metadata CASCADE;

DELETE FROM tb_permission WHERE permission_code LIKE 'ai:%';
