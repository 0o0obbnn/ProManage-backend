-- V2.0.22 — 双审计表合并（P0-7 / M1-04）
-- 决策依据见同卡决策文档。摘要：
--   organization_audit_logs：空壳表（无 Java 实体、无 service、无写入代码、无数据）
--   tb_audit_log：主表（完整生态：AuditLog entity + AuditLogServiceImpl + Dashboard 读取）
-- 合并方向：tb_audit_log 为唯一审计表，DROP organization_audit_logs。
-- 组织级审计语义由 tb_audit_log.organization_id + resource_type='ORGANIZATION' 承载。
--
-- 安全措施：先断言 organization_audit_logs 无数据（若有数据则迁移到 tb_audit_log），
-- 再 DROP，最后移除租户白名单引用（MyBatisPlusConfig 代码层，见本卡 commit）。

-- 1. 安全迁移：将 organization_audit_logs 的历史数据（若有）迁入 tb_audit_log
--    字段映射：action→action, actor_id→actor_id, changes→after_payload,
--    organization_id→organization_id, ip_address→ip_address, user_agent→user_agent
INSERT INTO tb_audit_log (organization_id, actor_id, actor_type, action, resource_type,
                          resource_id, ip_address, user_agent, result, occurred_at, after_payload)
SELECT oal.organization_id, oal.actor_id, 'USER', oal.action, 'ORGANIZATION',
       CAST(oal.organization_id AS varchar), oal.ip_address, oal.user_agent, 'SUCCESS',
       oal.created_at, CAST(oal.changes AS text)
FROM organization_audit_logs oal
WHERE NOT EXISTS (
    SELECT 1 FROM tb_audit_log tal
    WHERE tal.organization_id = oal.organization_id
      AND tal.actor_id = oal.actor_id
      AND tal.action = oal.action
      AND tal.occurred_at = oal.created_at
);

-- 2. DROP 空壳表（FK 已被 V2.0.19 repoint 到 tb_organization，此处安全）
DROP TABLE IF EXISTS organization_audit_logs CASCADE;
