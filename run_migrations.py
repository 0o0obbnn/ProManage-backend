#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
ProManage Supabase Flyway 迁移执行器
将 V2.0.5 → V2.0.23 的迁移通过 Supabase Management API 逐个执行到 Supabase 数据库，
并为每个成功执行的迁移插入 flyway_schema_history 记录。

依赖: 仅标准库 (urllib)，无需 requests。
用法: python3 run_migrations.py
"""

import json
import os
import re
import sys
import time
import urllib.error
import urllib.request

# ======================== 配置 ========================
PAT = os.environ.get("SUPABASE_PAT", "***REMOVED-SUPABASE-PAT***")
PROJECT_REF = os.environ.get("SUPABASE_PROJECT_REF", "xtzvxjvhvfmaghrznqli")
API_URL = ("https://api.supabase.com/v1/projects/"
           + PROJECT_REF + "/database/query")
# Cloudflare 会拦截 Python urllib 默认 User-Agent，必须自定义一个
USER_AGENT = "promanage-migrator/1.0"
INSTALLED_BY = "supabase-migrator-script"

# 迁移文件目录
MIGRATION_DIR = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "promanage-service", "src", "main", "resources", "db", "migration",
)

# 迁移列表（版本号 → 文件名），严格按版本号顺序
# 注意：不包含 rollback 脚本 (V2.0.19__..._rollback.sql)
MIGRATIONS = [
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
    ("2.0.19", "V2.0.19__rename_organization_table.sql"),  # 高风险
    ("2.0.20", "V2.0.20__seed_roles.sql"),
    ("2.0.21", "V2.0.21__seed_permissions.sql"),
    ("2.0.22", "V2.0.22__merge_audit_tables.sql"),
    ("2.0.23", "V2.0.23__seed_m2_audit_policy_permissions.sql"),
]

# 每次请求的超时（秒）
REQUEST_TIMEOUT = 120


# ======================== API 封装 ========================
def run_query(sql, timeout=REQUEST_TIMEOUT):
    """
    通过 Supabase Management API 执行单条 SQL。
    返回 dict: {'ok': True, 'result': ...} 或 {'ok': False, 'error': ..., 'status': ...}
    """
    headers = {
        "Authorization": "Bearer " + PAT,
        "Content-Type": "application/json",
        # Cloudflare 对默认 urllib UA 返回 1010 拦截，必须设置自定义 UA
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
        err_body = e.read().decode("utf-8", errors="replace")
        return {"ok": False, "error": err_body, "status": e.code}
    except Exception as e:  # noqa: BLE001
        return {"ok": False, "error": str(e), "status": None}


# ======================== 辅助函数 ========================
def read_migration_file(filename):
    path = os.path.join(MIGRATION_DIR, filename)
    with open(path, "r", encoding="utf-8") as f:
        return f.read(), path


def description_from_filename(filename):
    """
    从文件名提取 description（Flyway 约定：V<version>__<desc>.sql）
    例如 V2.0.7__create_tb_event_outbox.sql -> create tb event outbox
    """
    base = os.path.basename(filename)
    m = re.match(r"V[\d.]+__(.+?)\.sql$", base)
    if not m:
        return base.replace(".sql", "")
    desc = m.group(1)
    # 将 _ 替换为空格，符合 Flyway 默认存储格式
    return desc.replace("_", " ")


def compute_flyway_checksum(sql):
    """
    Flyway 的 CRC32 校验和（有符号 32 位）。
    Flyway 使用无符号 CRC32，但存储到 Postgres 的 integer 列时，
    integer 是有符号 32 位（范围 -2^31 ~ 2^31-1），所以超过 2^31-1 的值
    会被解释为负数。这里将无符号值转换为有符号表示，与 Flyway 实际存储一致。
    """
    import zlib
    data = sql.encode("utf-8")
    unsigned = zlib.crc32(data) & 0xFFFFFFFF
    # 转为有符号 32 位整数（与 Java/CRC32 -> int 行为一致，Flyway 即如此存储）
    if unsigned >= 0x80000000:
        return unsigned - 0x100000000
    return unsigned


def already_applied(version):
    """检查某版本是否已在 flyway_schema_history 中存在且成功。"""
    check = ("SELECT 1 FROM flyway_schema_history "
             "WHERE version = '" + version + "' AND success = true LIMIT 1")
    res = run_query(check)
    if res.get("ok") and isinstance(res.get("result"), list):
        return len(res["result"]) > 0
    return False


def get_max_installed_rank():
    """获取当前最大的 installed_rank。"""
    res = run_query("SELECT COALESCE(MAX(installed_rank), 0) AS mr FROM flyway_schema_history")
    if res.get("ok") and isinstance(res.get("result"), list) and res["result"]:
        try:
            return int(res["result"][0].get("mr", 0))
        except (ValueError, TypeError):
            return 0
    return 0


def insert_flyway_history(rank, version, description, script, checksum, exec_ms):
    """向 flyway_schema_history 插入一条成功记录。"""
    # escape single quotes
    def esc(s):
        return str(s).replace("'", "''")

    sql = (
        "INSERT INTO flyway_schema_history "
        "(installed_rank, version, description, type, script, checksum, "
        " installed_by, installed_on, execution_time, success) "
        "VALUES (" + str(rank) + ", "
        "'" + esc(version) + "', "
        "'" + esc(description) + "', "
        "'SQL', "
        "'" + esc(script) + "', "
        + str(checksum) + ", "
        "'" + esc(INSTALLED_BY) + "', "
        "now(), "
        + str(int(exec_ms)) + ", "
        "true)"
    )
    return run_query(sql)


# ======================== 主流程 ========================
def main():
    print("=" * 70)
    print("ProManage Supabase 迁移执行器")
    print("目标项目: " + PROJECT_REF)
    print("迁移目录: " + MIGRATION_DIR)
    print("迁移数量: " + str(len(MIGRATIONS)))
    print("=" * 70)

    # 0. 连通性测试
    print("\n[0] 连通性测试 ...")
    ping = run_query("SELECT 1 AS ok")
    if not ping.get("ok"):
        print("  ✗ 无法连接 Supabase API: " + str(ping.get("error")))
        sys.exit(1)
    print("  ✓ 连接正常")

    # 1. 确认起始 rank
    base_rank = get_max_installed_rank()
    print("\n[1] 当前最大 installed_rank = " + str(base_rank)
          + "  (下一个将从 " + str(base_rank + 1) + " 开始)")

    results = []  # (version, script, status, detail)
    success_count = 0
    fail_count = 0
    skipped_count = 0
    current_rank = base_rank

    for version, filename in MIGRATIONS:
        print("\n" + "-" * 70)
        print("[" + version + "] " + filename)

        # 幂等检查：已成功执行则跳过
        if already_applied(version):
            print("  ⊘ 已存在于 flyway_schema_history，跳过")
            results.append((version, filename, "SKIPPED", "already applied"))
            skipped_count += 1
            continue

        # 读取文件
        try:
            sql, path = read_migration_file(filename)
        except FileNotFoundError:
            print("  ✗ 文件不存在: " + path)
            results.append((version, filename, "FAIL", "file not found"))
            fail_count += 1
            continue

        print("  → 文件大小: " + str(len(sql)) + " 字符")

        # 执行完整 SQL（含 DO $$ 块，整体发送不拆分）
        t0 = time.time()
        res = run_query(sql)
        elapsed_ms = (time.time() - t0) * 1000.0

        if not res.get("ok"):
            err = res.get("error", "")
            # 截断过长错误
            err_short = err if len(err) <= 800 else (err[:800] + " ...(截断)")
            print("  ✗ 执行失败 (HTTP " + str(res.get("status")) + ")")
            print("    错误: " + err_short)
            results.append((version, filename, "FAIL", err_short))
            fail_count += 1
            # 失败后继续执行后续迁移（除非是结构性依赖，由后续迁移的 DDL 报错暴露）
            continue

        # 成功
        print("  ✓ 执行成功 (" + str(int(elapsed_ms)) + " ms)")

        # 插入 flyway_schema_history 记录
        current_rank += 1
        description = description_from_filename(filename)
        checksum = compute_flyway_checksum(sql)
        ins = insert_flyway_history(
            current_rank, version, description, filename, checksum, elapsed_ms
        )
        if ins.get("ok"):
            print("  ✓ flyway 记录已插入 (rank=" + str(current_rank)
                  + ", checksum=" + str(checksum) + ")")
            results.append((version, filename, "OK", ""))
            success_count += 1
        else:
            print("  ⚠ SQL 执行成功但插入 flyway 记录失败: "
                  + str(ins.get("error"))[:300])
            results.append((version, filename, "OK_NO_HISTORY",
                            "flyway insert failed: " + str(ins.get("error"))[:200]))
            success_count += 1

    # ======================== 汇总 ========================
    print("\n" + "=" * 70)
    print("迁移执行汇总")
    print("=" * 70)
    print("成功: " + str(success_count)
          + "  失败: " + str(fail_count)
          + "  跳过: " + str(skipped_count))
    if fail_count > 0:
        print("\n失败详情:")
        for version, filename, status, detail in results:
            if status == "FAIL":
                print("  - [" + version + "] " + filename)
                print("      " + detail)
    print()

    # ======================== 验证 ========================
    verify(results)
    return results


def verify(results):
    """执行后验证查询。"""
    print("=" * 70)
    print("迁移后验证")
    print("=" * 70)

    def show(title, sql):
        print("\n● " + title)
        res = run_query(sql)
        if not res.get("ok"):
            print("  ✗ 查询失败: " + str(res.get("error"))[:300])
            return None
        result = res.get("result")
        if isinstance(result, list):
            print("  " + json.dumps(result, ensure_ascii=False, indent=2)[:1500])
            return result
        print("  " + str(result)[:500])
        return result

    # 1. flyway_schema_history 全部 V2.0.x 记录
    show("flyway_schema_history 中 V2.0.x 记录",
         "SELECT installed_rank, version, description, success "
         "FROM flyway_schema_history WHERE version LIKE '2.0.%' "
         "ORDER BY installed_rank")

    # 2. 新建表是否可查
    tables = [
        "tb_document_access_logs", "tb_comment", "tb_event_outbox",
        "tb_event_consumed", "tb_job", "tb_document_folder",
        "tb_document_relation", "tb_document_anchor",
        "tb_document_edit_session", "tb_document_upload_session",
        "tb_test_plan", "tb_bug", "tb_bug_activity",
    ]
    tbl_in = ",".join("'" + t + "'" for t in tables)
    show("新建表存在性检查 (信息架构)",
         "SELECT table_name FROM information_schema.tables "
         "WHERE table_schema='public' AND table_name IN (" + tbl_in + ") "
         "ORDER BY table_name")

    # 3. 关键表行数（可查性）
    show("关键表行数",
         "SELECT "
         "(SELECT count(*) FROM tb_event_outbox) AS outbox, "
         "(SELECT count(*) FROM tb_job) AS job, "
         "(SELECT count(*) FROM tb_test_plan) AS test_plan, "
         "(SELECT count(*) FROM tb_bug) AS bug")

    # 4. tb_role 角色种子
    show("tb_role 角色种子 (id, code, name, deleted)",
         "SELECT id, role_code, role_name, deleted, sort "
         "FROM tb_role ORDER BY id")

    # 5. organizations 是否已重命名为 tb_organization
    org_check = show("组织表重命名状态",
         "SELECT "
         "(SELECT count(*) FROM information_schema.tables "
         " WHERE table_name='organizations') AS old_org_exists, "
         "(SELECT count(*) FROM information_schema.tables "
         " WHERE table_name='tb_organization') AS new_org_exists")
    # 兼容性：show 已打印，再单独读取结果做判断
    if isinstance(org_check, list) and org_check:
        row = org_check[0]
        old_e = row.get("old_org_exists")
        new_e = row.get("new_org_exists")
        if new_e in (1, "1") and old_e in (0, "0"):
            print("  ✓ organizations 已成功重命名为 tb_organization")
        elif new_e in (1, "1") and old_e in (1, "1"):
            print("  ⚠ tb_organization 存在但 organizations 仍存在（两表都在）")
        else:
            print("  ✗ 重命名状态异常: organizations=" + str(old_e)
                  + " tb_organization=" + str(new_e))

    # 6. 权限种子计数
    show("权限种子计数",
         "SELECT "
         "(SELECT count(*) FROM tb_permission WHERE deleted=false) AS perm_total, "
         "(SELECT count(*) FROM tb_role_permission) AS role_perm_mappings")

    # 7. organization_audit_logs 是否已被 DROP（V2.0.22）
    show("organization_audit_logs 表是否已 DROP (V2.0.22)",
         "SELECT count(*) AS cnt FROM information_schema.tables "
         "WHERE table_name='organization_audit_logs'")


if __name__ == "__main__":
    main()
