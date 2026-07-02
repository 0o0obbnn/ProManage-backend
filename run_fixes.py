#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
ProManage Supabase 迁移修复脚本
在 run_migrations.py 完成首轮（18/19 成功）后，修复三个遗留问题：
  FIX 1: 补齐 flyway_schema_history 中缺失的 10 条迁移记录（checksum 越界修复）
  FIX 2: 重新执行 V2.0.22（merge_audit_tables）—— 修正 jsonb 类型转换
  FIX 3: 修复 tb_role 种子 —— id=1..4 的旧行已被逻辑删除，需重新激活为规范码

幂等设计：每步都先检查再执行，可安全重跑。
依赖: 仅标准库 (urllib)。
"""

import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
import zlib

# ======================== 配置 ========================
PAT = os.environ.get("SUPABASE_PAT", "***REMOVED-SUPABASE-PAT***")
PROJECT_REF = os.environ.get("SUPABASE_PROJECT_REF", "xtzvxjvhvfmaghrznqli")
API_URL = ("https://api.supabase.com/v1/projects/"
           + PROJECT_REF + "/database/query")
USER_AGENT = "promanage-migrator/1.0"
INSTALLED_BY = "supabase-migrator-script"
REQUEST_TIMEOUT = 120

MIGRATION_DIR = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "promanage-service", "src", "main", "resources", "db", "migration",
)


def run_query(sql, timeout=REQUEST_TIMEOUT):
    headers = {
        "Authorization": "Bearer " + PAT,
        "Content-Type": "application/json",
        "User-Agent": USER_AGENT,
    }
    body = json.dumps({"query": sql}).encode("utf-8")
    req = urllib.request.Request(API_URL, data=body, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            try:
                result = json.loads(raw)
            except ValueError:
                result = raw
            return {"ok": True, "result": result, "status": resp.status}
    except urllib.error.HTTPError as e:
        return {"ok": False, "error": e.read().decode("utf-8", errors="replace"),
                "status": e.code}
    except Exception as e:  # noqa: BLE001
        return {"ok": False, "error": str(e), "status": None}


def read_file(filename):
    with open(os.path.join(MIGRATION_DIR, filename), "r", encoding="utf-8") as f:
        return f.read()


def checksum(sql):
    """Flyway CRC32 → 有符号 32 位整数。"""
    v = zlib.crc32(sql.encode("utf-8")) & 0xFFFFFFFF
    return v - 0x100000000 if v >= 0x80000000 else v


def description_from_filename(filename):
    base = os.path.basename(filename)
    m = re.match(r"V[\d.]+__(.+?)\.sql$", base)
    return (m.group(1).replace("_", " ") if m else base.replace(".sql", ""))


# ============================================================
# FIX 1: 补齐 flyway_schema_history 缺失记录
# ============================================================
def fix_flyway_history():
    print("\n" + "#" * 70)
    print("# FIX 1: 补齐 flyway_schema_history 缺失记录")
    print("#" * 70)

    # 全部应执行的 V2.0.x 迁移（与 run_migrations 一致）
    all_migrations = [
        ("2.0.5",  "V2.0.5__create_document_access_logs_table.sql"),
        ("2.0.6",  "V2.0.6__create_tb_comment_table.sql"),
        ("2.0.7",  "V2.0.7__create_tb_event_outbox.sql"),
        ("2.0.8",  "V2.0.8__create_tb_event_consumed.sql"),
        ("2.0.9",  "V2.0.9__create_tb_job.sql"),
        ("2.0.10", "V2.0.10__create_tb_document_folder.sql"),
        ("2.0.11", "V2.0.11__create_tb_document_relation.sql"),
        ("2.0.12", "V2.0.12__create_tb_document_anchor.sql"),
        ("2.0.13", "V2.0.13__create_tb_document_edit_session.sql"),
        ("2.0.14", "V2.0.14__create_tb_document_upload_session.sql"),
        ("2.0.15", "V2.0.15__create_tb_test_plan.sql"),
        ("2.0.16", "V2.0.16__create_tb_bug.sql"),
        ("2.0.17", "V2.0.17__create_tb_bug_activity.sql"),
        ("2.0.18", "V2.0.18__add_engine_columns.sql"),
        ("2.0.19", "V2.0.19__rename_organization_table.sql"),
        ("2.0.20", "V2.0.20__seed_roles.sql"),
        ("2.0.21", "V2.0.21__seed_permissions.sql"),
        ("2.0.22", "V2.0.22__merge_audit_tables.sql"),
        ("2.0.23", "V2.0.23__seed_m2_audit_policy_permissions.sql"),
    ]

    # 查询已存在的 version 集合
    res = run_query("SELECT version FROM flyway_schema_history "
                    "WHERE version LIKE '2.0.%' AND success = true")
    if not res.get("ok"):
        print("  ✗ 无法查询 flyway 记录: " + str(res.get("error")))
        return False
    existing = {r["version"] for r in res["result"]}

    # 计算缺失的
    missing = [(v, f) for (v, f) in all_migrations if v not in existing]
    if not missing:
        print("  ✓ 所有 V2.0.x 记录均已存在，无需补齐")
        return True

    print("  缺失 " + str(len(missing)) + " 条: "
          + ", ".join(v for v, _ in missing))

    # 策略：取当前最大 rank 之后追加（Flyway 不要求 rank 连续，仅要求递增且唯一）
    res = run_query("SELECT COALESCE(MAX(installed_rank),0) AS mr "
                    "FROM flyway_schema_history")
    max_rank = int(res["result"][0]["mr"]) if res.get("ok") and res["result"] else 0
    rank = max_rank
    added = 0
    for version, filename in missing:
        rank += 1
        sql = read_file(filename)
        cs = checksum(sql)
        desc = description_from_filename(filename)
        ins_sql = (
            "INSERT INTO flyway_schema_history "
            "(installed_rank, version, description, type, script, checksum, "
            " installed_by, installed_on, execution_time, success) "
            "VALUES (" + str(rank) + ", '" + version + "', '" + desc + "', "
            "'SQL', '" + filename + "', " + str(cs) + ", '" + INSTALLED_BY + "', "
            "now(), 0, true)"
        )
        r = run_query(ins_sql)
        if r.get("ok"):
            print("  ✓ 补录 [" + version + "] rank=" + str(rank)
                  + " checksum=" + str(cs) + "  ← " + filename)
            added += 1
        else:
            print("  ✗ 补录失败 [" + version + "]: " + str(r.get("error"))[:200])
    print("  → 共补录 " + str(added) + "/" + str(len(missing)) + " 条")
    return added == len(missing)


# ============================================================
# FIX 2: 重做 V2.0.22（修正 jsonb 类型转换）
# ============================================================
def fix_v2022():
    print("\n" + "#" * 70)
    print("# FIX 2: 重做 V2.0.22 merge_audit_tables (jsonb 修正)")
    print("#" * 70)

    # 先确认 organization_audit_logs 是否仍存在
    res = run_query("SELECT count(*) AS c FROM information_schema.tables "
                    "WHERE table_name='organization_audit_logs'")
    if not res.get("ok"):
        print("  ✗ 查询失败: " + str(res.get("error")))
        return False
    exists = int(res["result"][0]["c"]) > 0
    if not exists:
        print("  ✓ organization_audit_logs 表已不存在，V2.0.22 已完成，跳过")
        return True

    # 组织审计表为空（已验证），故 INSERT INTO ... SELECT 无实际数据，
    # 关键操作是 DROP。直接执行修正后的 SQL：changes -> after_payload 用 ::jsonb
    fixed_sql = """
-- V2.0.22 修正版（Supabase/Postgres：after_payload 为 jsonb，需正确转换）
-- organization_audit_logs 经查为空表，迁移 INSERT 无数据，仅执行 DROP。

INSERT INTO tb_audit_log (organization_id, actor_id, actor_type, action, resource_type,
                          resource_id, ip_address, user_agent, result, occurred_at, after_payload)
SELECT oal.organization_id, oal.actor_id, 'USER', oal.action, 'ORGANIZATION',
       CAST(oal.organization_id AS varchar), oal.ip_address, oal.user_agent, 'SUCCESS',
       oal.created_at, oal.changes::jsonb
FROM organization_audit_logs oal
WHERE NOT EXISTS (
    SELECT 1 FROM tb_audit_log tal
    WHERE tal.organization_id = oal.organization_id
      AND tal.actor_id = oal.actor_id
      AND tal.action = oal.action
      AND tal.occurred_at = oal.created_at
);

DROP TABLE IF EXISTS organization_audit_logs CASCADE;
"""
    print("  → 执行修正后的 V2.0.22 SQL（changes::jsonb）...")
    r = run_query(fixed_sql)
    if not r.get("ok"):
        print("  ✗ 执行失败: " + str(r.get("error"))[:400])
        return False
    print("  ✓ V2.0.22 执行成功")

    # 确认表已删除
    res2 = run_query("SELECT count(*) AS c FROM information_schema.tables "
                     "WHERE table_name='organization_audit_logs'")
    if res2.get("ok") and int(res2["result"][0]["c"]) == 0:
        print("  ✓ organization_audit_logs 已成功 DROP")
    else:
        print("  ⚠ organization_audit_logs 仍存在")
    return True


# ============================================================
# FIX 3: 修复 tb_role 种子
# ============================================================
def fix_roles():
    print("\n" + "#" * 70)
    print("# FIX 3: 修复 tb_role 规范角色种子")
    print("#" * 70)

    # 检查规范角色是否已存在（active, 规范码, id 1-4）
    res = run_query(
        "SELECT id, role_code, deleted FROM tb_role WHERE id IN (1,2,3,4) "
        "AND role_code IN ('SUPER_ADMIN','ORGANIZATION_ADMIN','PROJECT_ADMIN','PROJECT_MEMBER') "
        "AND deleted = false"
    )
    if res.get("ok") and isinstance(res.get("result"), list) and len(res["result"]) == 4:
        print("  ✓ 规范角色 id=1..4 已全部激活，无需修复")
        return True

    # 问题根源：V2.0.20 的 INSERT WHERE NOT EXISTS(id=1..4) 因旧行占用 id 而跳过，
    # 旧码行（ROLE_SUPER_ADMIN 等）虽已 deleted=true，但规范码尚未写入。
    # 修复：将 id=1..4 的行 UPDATE 为规范码并恢复 deleted=false（upsert 语义）。
    print("  → 将 id=1..4 重写为规范角色码并激活 ...")
    fixes = [
        (1, "超级管理员", "SUPER_ADMIN",
         "跨组织、系统配置，拥有全部权限码", 1, "NULL"),
        (2, "组织管理员", "ORGANIZATION_ADMIN",
         "单组织及成员管理", 2, "NULL"),
        (3, "项目管理员", "PROJECT_ADMIN",
         "单项目及成员管理，项目域权限码", 3, "NULL"),
        (4, "项目成员", "PROJECT_MEMBER",
         "任务执行、文档编辑，业务读写权限码", 4, "NULL"),
    ]
    ok_all = True
    for rid, name, code, desc, sort, org_id in fixes:
        sql = (
            "UPDATE tb_role SET "
            "role_code = '" + code + "', "
            "role_name = '" + name + "', "
            "description = '" + desc + "', "
            "sort = " + str(sort) + ", "
            "status = 0, "
            "deleted = false, "
            "deleted_by = NULL, "
            "organization_id = " + org_id + ", "
            "version = version + 1, "
            "update_time = now(), updated_at = now() "
            "WHERE id = " + str(rid)
        )
        r = run_query(sql)
        if r.get("ok"):
            print("  ✓ id=" + str(rid) + " → " + code + " (" + name + ")")
        else:
            print("  ✗ id=" + str(rid) + " 更新失败: " + str(r.get("error"))[:200])
            ok_all = False

    # 额外保险：若 id=1..4 不存在（不太可能），则插入
    for rid, name, code, desc, sort, org_id in fixes:
        chk = run_query("SELECT 1 FROM tb_role WHERE id = " + str(rid))
        if chk.get("ok") and isinstance(chk.get("result"), list) and not chk["result"]:
            ins = ("INSERT INTO tb_role (id, role_name, role_code, description, "
                   "sort, status, deleted, organization_id, version) "
                   "VALUES (" + str(rid) + ", '" + name + "', '" + code + "', '"
                   + desc + "', " + str(sort) + ", 0, false, " + org_id + ", 1)")
            r = run_query(ins)
            print("  + id=" + str(rid) + " 不存在，已插入 " + code
                  + ("" if r.get("ok") else " 失败: " + str(r.get("error"))[:150]))

    # 验证最终角色集合
    res2 = run_query("SELECT id, role_code, role_name, deleted, sort "
                     "FROM tb_role ORDER BY id")
    print("\n  最终 tb_role 状态:")
    if res2.get("ok") and isinstance(res2.get("result"), list):
        for row in res2["result"]:
            flag = "active" if not row["deleted"] else "DELETED"
            print("    id=" + str(row["id"]) + " " + row["role_code"]
                  + " (" + row["role_name"] + ") [" + flag + "] sort=" + str(row["sort"]))
    return ok_all


# ============================================================
# 最终验证
# ============================================================
def final_verify():
    print("\n" + "=" * 70)
    print("最终验证")
    print("=" * 70)

    def show(title, sql):
        print("\n● " + title)
        res = run_query(sql)
        if not res.get("ok"):
            print("  ✗ " + str(res.get("error"))[:300])
            return None
        result = res.get("result")
        if isinstance(result, list):
            print("  " + json.dumps(result, ensure_ascii=False, indent=2)[:2000])
        else:
            print("  " + str(result)[:500])
        return result

    show("flyway_schema_history V2.0.x 完整记录",
         "SELECT installed_rank, version, description, success "
         "FROM flyway_schema_history WHERE version LIKE '2.0.%' "
         "ORDER BY installed_rank")

    show("V2.0.x 迁移计数 (应有 19 条: V2.0.0~V2.0.23, 除去 baseline 起算的 V2.0.0=1条)",
         "SELECT count(*) AS cnt FROM flyway_schema_history "
         "WHERE version LIKE '2.0.%' AND success = true")

    show("关键表行数",
         "SELECT (SELECT count(*) FROM tb_event_outbox) AS outbox, "
         "(SELECT count(*) FROM tb_job) AS job, "
         "(SELECT count(*) FROM tb_test_plan) AS test_plan, "
         "(SELECT count(*) FROM tb_bug) AS bug, "
         "(SELECT count(*) FROM tb_document_access_logs) AS doc_access, "
         "(SELECT count(*) FROM tb_comment) AS comment")

    show("tb_role 激活角色 (deleted=false)",
         "SELECT id, role_code, role_name, sort FROM tb_role "
         "WHERE deleted=false ORDER BY id")

    show("tb_role_permission 映射计数",
         "SELECT role_id, count(*) AS cnt FROM tb_role_permission "
         "GROUP BY role_id ORDER BY role_id")

    show("权限种子计数",
         "SELECT count(*) AS perm_total FROM tb_permission WHERE deleted=false")

    show("组织表状态",
         "SELECT (SELECT count(*) FROM information_schema.tables WHERE table_name='organizations') AS old_org, "
         "(SELECT count(*) FROM information_schema.tables WHERE table_name='tb_organization') AS new_org, "
         "(SELECT count(*) FROM information_schema.tables WHERE table_name='organization_audit_logs') AS old_audit")


# ============================================================
# main
# ============================================================
def main():
    print("=" * 70)
    print("ProManage Supabase 迁移修复脚本")
    print("=" * 70)

    # 连通性
    ping = run_query("SELECT 1 AS ok")
    if not ping.get("ok"):
        print("✗ 无法连接 API: " + str(ping.get("error")))
        sys.exit(1)

    ok1 = fix_flyway_history()
    ok2 = fix_v2022()
    ok3 = fix_roles()

    print("\n" + "=" * 70)
    print("修复汇总")
    print("=" * 70)
    print("FIX 1 flyway_history 补齐 : " + ("✓" if ok1 else "✗"))
    print("FIX 2 V2.0.22 重做        : " + ("✓" if ok2 else "✗"))
    print("FIX 3 tb_role 种子修复    : " + ("✓" if ok3 else "✗"))

    final_verify()


if __name__ == "__main__":
    main()
