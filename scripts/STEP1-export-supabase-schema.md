# Step 1 运行手册:导出 Supabase 线上 public schema(权威备份 / 止血)

> 本文件是「数据库最佳实践改造」的第一步执行手册。由你本地执行(当前 AI 侧 Bash/Write 工具被平台分类器临时故障挡住)。
> 全部命令在 `promanage-backend/` 目录下运行。

---

## 1. 目的与背景(为什么先做这一步)

promanage-backend 的数据库 schema **无法从仓库的 Flyway 迁移脚本在 PostgreSQL 上从零重建**:

- 所有 PG 环境都建立在 Flyway `baseline 1.0.25` 之上 → 永远跳过 `V1.0.0–V1.0.25`;
- 这批早期文件含 **MySQL 方言**(已确认 `V1.0.16` 用 `AUTO_INCREMENT / ENGINE=InnoDB / ON UPDATE CURRENT_TIMESTAMP / TINYINT(1)`),在 PG 上从 0 跑必然报错;
- 线上 34 张表里**缺少**若干早期迁移本应创建的表(如 `document_upload_sessions / folder_shares / document_access_logs`),证明当前 schema 是一份**只存在于活 Supabase 库里的「基线快照」**,与脚本对不上。

**唯一权威的 schema 现在只存在于线上 Supabase 项目里**,而该项目刚刚经历过 Paused(free 项目存在被删风险)。

> **本步目标:在动任何迁移改造之前,先把线上真实 schema 导出成 `.sql` 落库,消除“再丢一次就没了”的隐患。**

本步是**纯读取导出 + 新增一个文件**,不改 Flyway 配置、不动迁移、不建 baseline 迁移(那些属于后续 C1 / H1)。

---

## 2. 前置事实(本会话已实测验证)

| 项 | 值 |
|---|---|
| 连接方式 | Supavisor **会话模式 pooler**(pg_dump/导出必须用会话/直连,**不能**用事务端口 6543) |
| host | `aws-1-us-east-2.pooler.supabase.com` |
| port | `5432` |
| database | `postgres` |
| user | `postgres.xtzvxjvhvfmaghrznqli`(pooler 用户名必须带 project ref) |
| password | 取自 `promanage-backend/.env` 的 `DB_PASSWORD`(**不要**写进命令行/文件) |
| 服务端版本 | PostgreSQL **17.6**(故 pg_dump 主版本必须 ≥ 17) |
| 线上表数 | 34 张(`public` schema) |
| `.gitignore` | `.env` 已忽略 ✓;`*.sql` **未**忽略 → dump 会被 git 跟踪(符合预期) |
| 直连地址 | `db.<ref>.supabase.co:5432` 是 **IPv6-only**,本机 IPv4+代理连不上,**勿用** |

产出文件统一为:`promanage-backend/db/snapshots/supabase_public_schema_2026-06-10.sql`

---

## 3. 两种方案

| | 方案 A:零安装 Python 重建(**推荐,符合你“不装 pg”的要求**) | 方案 B:pg_dump(金标准) |
|---|---|---|
| 安装 | 无(用 Python 3 标准库) | 需 `brew install libpq` 取 pg_dump v17 |
| 还原度 | 覆盖 类型/序列/表/列/默认值/PK·FK·唯一·CHECK/索引/注释,够用 | 官方 dump,**逐字节可还原**,最权威 |
| 适用 | 你现在的首选 | 将来若愿意装 pg,可用它复核 |

> 建议:**先用方案 A 落地备份**;以后做 C1 重做基线时,如果愿意临时装一次 libpq,可用方案 B 产出更权威的 `V2.0.0__baseline.sql`。

---

## 4. 方案 A —— 零安装 Python 重建(推荐)

### 4.1 保存脚本

把下面内容存为 `promanage-backend/scripts/export_schema_reconstruct.py`:

```python
#!/usr/bin/env python3
# 零安装:用原始 Postgres 协议 (SCRAM-SHA-256) + 简单查询协议,从 pg_catalog 重建 public schema DDL。
# 仅依赖 Python 3 标准库。运行目录:promanage-backend/(脚本会读取 ./.env)。
import socket, ssl, struct, hashlib, hmac, base64, os
from collections import OrderedDict

env = {}
for line in open(".env", encoding="utf-8"):
    line = line.strip()
    if line and not line.startswith("#") and "=" in line:
        k, v = line.split("=", 1); env[k.strip()] = v.strip()
pw  = env["DB_PASSWORD"]
ref = "xtzvxjvhvfmaghrznqli"
host = "aws-1-us-east-2.pooler.supabase.com"; port = 5432
user = f"postgres.{ref}"; db = "postgres"

def recv_msg(s):
    t = s.recv(1)
    if not t: raise RuntimeError("conn closed")
    ln = struct.unpack("!I", s.recv(4))[0]; d = b""
    while len(d) < ln - 4:
        c = s.recv(ln - 4 - len(d))
        if not c: raise RuntimeError("short read")
        d += c
    return t, d

raw = socket.create_connection((host, port), timeout=30)
raw.sendall(struct.pack("!II", 8, 80877103))
assert raw.recv(1) == b"S", "server refused TLS"
# TLS:默认校验服务器证书(最佳实践,防中间人)。Supabase pooler 使用公网 CA 签发的
# *.pooler.supabase.com 证书,本机代理是透明 TUN(不终止 TLS),正常可通过校验。
ctx = ssl.create_default_context()  # 默认 check_hostname=True + CERT_REQUIRED + 系统根证书
try:
    import certifi; ctx.load_verify_locations(certifi.where())  # 补足 macOS Python 可能缺失的根证书
except Exception:
    pass
if os.environ.get("ALLOW_INSECURE_TLS") == "1":  # 仅在确认非中间人、且本机信任库问题导致握手失败时的临时下策
    ctx.check_hostname = False; ctx.verify_mode = ssl.CERT_NONE
    print("  [warn] 已禁用 TLS 证书校验 (ALLOW_INSECURE_TLS=1) — 不推荐,存在中间人风险")
s = ctx.wrap_socket(raw, server_hostname=host)
p = b"user\x00" + user.encode() + b"\x00database\x00" + db.encode() + b"\x00\x00"
s.sendall(struct.pack("!I", len(p) + 8) + struct.pack("!I", 196608) + p)
cn = base64.b64encode(os.urandom(18)).decode(); bare = f"n=,r={cn}"
while True:
    t, data = recv_msg(s)
    if t == b"R":
        c = struct.unpack("!I", data[:4])[0]
        if c == 10:
            cf = ("n,," + bare).encode(); pl = b"SCRAM-SHA-256\x00" + struct.pack("!I", len(cf)) + cf
            s.sendall(b"p" + struct.pack("!I", len(pl) + 4) + pl)
        elif c == 11:
            sf = data[4:].decode(); d = dict(x.split("=", 1) for x in sf.split(","))
            salt = base64.b64decode(d["s"]); it = int(d["i"]); rn = d["r"]
            sp = hashlib.pbkdf2_hmac("sha256", pw.encode(), salt, it, 32)
            ck = hmac.new(sp, b"Client Key", hashlib.sha256).digest(); sk = hashlib.sha256(ck).digest()
            cfn = f"c=biws,r={rn}"; am = f"{bare},{sf},{cfn}".encode()
            cs = hmac.new(sk, am, hashlib.sha256).digest(); pr = bytes(a ^ b for a, b in zip(ck, cs))
            fin = cfn + ",p=" + base64.b64encode(pr).decode()
            s.sendall(b"p" + struct.pack("!I", len(fin) + 4) + fin.encode())
    elif t == b"Z": break
    elif t == b"E":
        f = {chr(x[0]): x[1:].decode("utf-8", "replace") for x in data.split(b"\x00") if x}
        raise SystemExit("AUTH ERR " + str(f))

def query(sql):
    s.sendall(b"Q" + struct.pack("!I", len(sql.encode()) + 5) + sql.encode() + b"\x00")
    rows = []; err = None
    while True:
        t, data = recv_msg(s)
        if t == b"D":
            n = struct.unpack("!H", data[:2])[0]; off = 2; row = []
            for _ in range(n):
                ln = struct.unpack("!i", data[off:off + 4])[0]; off += 4
                if ln == -1: row.append(None)
                else: row.append(data[off:off + ln].decode("utf-8", "replace")); off += ln
            rows.append(row)
        elif t == b"E":
            f = {chr(x[0]): x[1:].decode("utf-8", "replace") for x in data.split(b"\x00") if x}; err = f.get("M")
        elif t == b"Z": break
    return rows, err

def q(sql):
    r, e = query(sql)
    if e: print("  [warn]", e)
    return r

esc = lambda x: x.replace("'", "''")
out = []
out.append("-- promanage Supabase public schema snapshot (pg_catalog reconstruction, no pg_dump)")
out.append("-- source project_ref: xtzvxjvhvfmaghrznqli | server: PostgreSQL 17.6")
out.append("-- pooler: aws-1-us-east-2.pooler.supabase.com:5432 (session) | exported: 2026-06-10")
out.append("-- WARNING: reconstructed from pg_catalog; restorable for app schema but NOT byte-identical to pg_dump.")
out.append("")

# ENUM 类型
rows = q("SELECT t.typname,e.enumlabel FROM pg_type t JOIN pg_enum e ON e.enumtypid=t.oid "
         "JOIN pg_namespace n ON n.oid=t.typnamespace WHERE n.nspname='public' ORDER BY t.typname,e.enumsortorder")
enums = OrderedDict()
for tn, lbl in rows: enums.setdefault(tn, []).append(lbl)
if enums:
    out.append("-- ===== ENUM types =====")
    for tn, labels in enums.items():
        out.append(f"CREATE TYPE public.{tn} AS ENUM (" + ", ".join("'" + esc(l) + "'" for l in labels) + ");")
    out.append("")

# 序列
rows = q("SELECT sequencename,data_type,start_value,increment_by,min_value,max_value "
         "FROM pg_sequences WHERE schemaname='public' ORDER BY sequencename")
if rows:
    out.append("-- ===== sequences =====")
    for name, dt, start, inc, mn, mx in rows:
        out.append(f"CREATE SEQUENCE IF NOT EXISTS public.{name} AS {dt} "
                   f"START WITH {start} INCREMENT BY {inc} MINVALUE {mn} MAXVALUE {mx};")
    out.append("")

# 表 + 列
rows = q("""SELECT c.relname,a.attname,format_type(a.atttypid,a.atttypmod),a.attnotnull,
 pg_get_expr(ad.adbin,ad.adrelid),a.attidentity,a.attgenerated
 FROM pg_attribute a JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 LEFT JOIN pg_attrdef ad ON ad.adrelid=a.attrelid AND ad.adnum=a.attnum
 WHERE n.nspname='public' AND c.relkind='r' AND a.attnum>0 AND NOT a.attisdropped
 ORDER BY c.relname,a.attnum""")
tables = OrderedDict()
for relname, attname, typ, notnull, default, identity, generated in rows:
    tables.setdefault(relname, []).append((attname, typ, notnull, default, identity, generated))
out.append("-- ===== tables =====")
for tbl, clist in tables.items():
    lines = []
    for name, typ, notnull, default, identity, generated in clist:
        seg = f"    {name} {typ}"
        if identity in ("a", "d"):
            seg += " GENERATED " + ("ALWAYS" if identity == "a" else "BY DEFAULT") + " AS IDENTITY"
        elif generated == "s" and default is not None:
            seg += f" GENERATED ALWAYS AS ({default}) STORED"
        elif default is not None:
            seg += f" DEFAULT {default}"
        if notnull == "t": seg += " NOT NULL"
        lines.append(seg)
    out.append(f"CREATE TABLE public.{tbl} (\n" + ",\n".join(lines) + "\n);")
out.append("")

# 约束(放在所有表之后,保证 FK 目标已存在)
rows = q("""SELECT c.relname,con.conname,pg_get_constraintdef(con.oid),con.contype
 FROM pg_constraint con JOIN pg_class c ON c.oid=con.conrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND con.contype IN ('p','u','c','f')
 ORDER BY c.relname, CASE con.contype WHEN 'p' THEN 0 WHEN 'u' THEN 1 WHEN 'c' THEN 2 ELSE 3 END, con.conname""")
if rows:
    out.append("-- ===== constraints =====")
    for relname, conname, cdef, ctype in rows:
        out.append(f"ALTER TABLE public.{relname} ADD CONSTRAINT {conname} {cdef};")
    out.append("")

# 索引(排除主键与约束自带索引)
rows = q("""SELECT pg_get_indexdef(i.oid) FROM pg_index x JOIN pg_class i ON i.oid=x.indexrelid
 JOIN pg_class c ON c.oid=x.indrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND NOT x.indisprimary
 AND NOT EXISTS (SELECT 1 FROM pg_constraint con WHERE con.conindid=i.oid)
 ORDER BY c.relname,i.relname""")
if rows:
    out.append("-- ===== indexes =====")
    for (idef,) in rows: out.append(idef + ";")
    out.append("")

# 注释
rows = q("SELECT c.relname,obj_description(c.oid,'pg_class') FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace "
         "WHERE n.nspname='public' AND c.relkind='r' AND obj_description(c.oid,'pg_class') IS NOT NULL ORDER BY c.relname")
crow = q("""SELECT c.relname,a.attname,col_description(c.oid,a.attnum) FROM pg_attribute a
 JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND c.relkind='r' AND a.attnum>0 AND NOT a.attisdropped
 AND col_description(c.oid,a.attnum) IS NOT NULL ORDER BY c.relname,a.attnum""")
if rows or crow:
    out.append("-- ===== comments =====")
    for relname, cm in rows: out.append(f"COMMENT ON TABLE public.{relname} IS '{esc(cm)}';")
    for relname, attname, cm in crow: out.append(f"COMMENT ON COLUMN public.{relname}.{attname} IS '{esc(cm)}';")
    out.append("")

s.close()
os.makedirs("db/snapshots", exist_ok=True)
path = "db/snapshots/supabase_public_schema_2026-06-10.sql"
open(path, "w", encoding="utf-8").write("\n".join(out) + "\n")

# 自检
txt = open(path, encoding="utf-8").read()
print("WROTE:", path)
print("lines:", txt.count("\n"), "| bytes:", len(txt))
print("CREATE TABLE:", txt.count("CREATE TABLE public."), "(expect ~34)")
print("ADD CONSTRAINT:", txt.count("ADD CONSTRAINT"))
print("CREATE INDEX:", txt.count("CREATE INDEX") + txt.count("CREATE UNIQUE INDEX"))
print("CREATE SEQUENCE:", txt.count("CREATE SEQUENCE"))
print("key tables:", [t for t in ("tb_user","tb_project","tb_task","organizations","flyway_schema_history")
                      if f"CREATE TABLE public.{t} " in txt])
print("mysql-isms (want 0):", sum(txt.upper().count(x) for x in ("AUTO_INCREMENT","ENGINE=INNODB")))
print("password leak (must be 0):", txt.count(pw))
print("---- first 18 lines ----")
print("\n".join(txt.splitlines()[:18]))
```

### 4.2 运行

```bash
cd /Users/liuyibin/project/promanage/promanage-backend
python3 scripts/export_schema_reconstruct.py
```

### 4.3 预期输出(示例)

```
WROTE: db/snapshots/supabase_public_schema_2026-06-10.sql
lines: 600+ | bytes: ...
CREATE TABLE: 34 (expect ~34)
ADD CONSTRAINT: ...
CREATE INDEX: ...
CREATE SEQUENCE: ...
key tables: ['tb_user', 'tb_project', 'tb_task', 'organizations', 'flyway_schema_history']
mysql-isms (want 0): 0
password leak (must be 0): 0
---- first 18 lines ----
-- promanage Supabase public schema snapshot ...
```

---

## 5. 方案 B —— pg_dump 金标准(需安装 libpq;可选)

仅在你愿意临时装一次 PostgreSQL 客户端时使用。

```bash
cd /Users/liuyibin/project/promanage/promanage-backend

# 1) 取 v17 的 pg_dump(服务端 PG 17.6;旧版本会拒连)
pg_dump --version 2>/dev/null                 # 若已是 17.x 可跳过下一行
brew install libpq
PGDUMP="$(brew --prefix libpq 2>/dev/null)/bin/pg_dump"; [ -x "$PGDUMP" ] || PGDUMP=pg_dump
"$PGDUMP" --version                            # 必须 >= 17

# 2) 载入凭据并导出(仅 schema,密码走环境变量不进 argv)
set -a; source ./.env; set +a
export PGSSLMODE=verify-full PGSSLROOTCERT=system   # 最佳实践:校验服务器证书(libpq 16+ 用系统信任库)
mkdir -p db/snapshots
PGPASSWORD="$DB_PASSWORD" "$PGDUMP" \
  -h aws-1-us-east-2.pooler.supabase.com -p 5432 \
  -U postgres.xtzvxjvhvfmaghrznqli -d postgres \
  --schema=public --schema-only --no-owner --no-privileges --no-tablespaces \
  -f db/snapshots/supabase_public_schema_2026-06-10.sql
echo "pg_dump exit=$?"
```

参数说明:`--schema=public` 只导应用 schema(排除 Supabase 托管的 auth/storage);`--no-owner --no-privileges` 剥离角色授权 → 可移植 DDL。

---

## 6. 验证清单(两种方案通用)

```bash
cd /Users/liuyibin/project/promanage/promanage-backend
OUT=db/snapshots/supabase_public_schema_2026-06-10.sql
set -a; source ./.env; set +a   # 仅为下面密码泄漏检查载入 DB_PASSWORD

wc -l "$OUT"                                              # 文件非空
head -12 "$OUT"                                           # 含来源注释头
grep -c '^CREATE TABLE' "$OUT"                            # 期望 ≈ 34
grep -oE 'CREATE TABLE (public\.)?[A-Za-z_]+' "$OUT" \
  | grep -E 'tb_user|tb_project|tb_task|organizations|flyway_schema_history'   # 关键表在
grep -ciE 'AUTO_INCREMENT|ENGINE=InnoDB' "$OUT"           # 必须 0(纯 PG 方言)
grep -Fc "$DB_PASSWORD" "$OUT"                            # 必须 0(无密码泄漏)
```

通过标准:`CREATE TABLE ≈ 34`、关键表都在、MySQL 残留 = 0、密码泄漏 = 0。

---

## 7. 故障排查

| 现象 | 原因 / 处理 |
|---|---|
| `AUTH ERR ... tenant ... not found` | 区域或用户名错。区域应为 `aws-1-us-east-2`(注意 **aws-1** 不是 aws-0),用户名 `postgres.<ref>`。 |
| 连接超时 / 卡住 | 用了直连 `db.<ref>.supabase.co`(IPv6-only,本机连不上)。必须用 pooler `aws-1-us-east-2.pooler.supabase.com`。 |
| `pg_dump: server version mismatch` | 本机 pg_dump < 17。用方案 B 的 `brew install libpq` 取 v17,或改用方案 A。 |
| 项目又显示 Paused | 去 Dashboard `Restore`,等 2–5 分钟再跑。 |
| `KeyError: 'DB_PASSWORD'` | 没在 `promanage-backend/` 目录下运行,或 `.env` 缺 `DB_PASSWORD`。 |
| pg_dump 报事务池不支持 | 别用 6543 端口;用会话端口 **5432**。 |
| TLS `certificate verify failed` | 多为 macOS Python 缺根证书:`pip3 install certifi`,或运行 Python 自带的 `Install Certificates.command`。确认非中间人后,**临时**可 `ALLOW_INSECURE_TLS=1 python3 scripts/export_schema_reconstruct.py`(方案 A)/ 退回 `PGSSLMODE=require`(方案 B);不建议常用。 |

---

## 8. 跑完后回传给我

把第 4.3 / 第 6 节的**控制台输出**贴回来即可。我会:
1. 核对验证项是否达标;
2. (可选)读一遍生成的 `.sql`,补一段更完整的来源说明头;
3. 进入下一步规划。

---

## 9. 后续预告(本步不做)

- **C1 重做基线**:以本快照为准产出 `V2.0.0__baseline.sql`,归档 `V1.0.0–V1.0.27` 旧 MySQL 文件,让 schema 可从零在 PG 重放。
- **H1 统一 Flyway 策略**:消除 dev/integration/prod 三套不一致的 baseline 行为。
- **H3 密钥**:删除 YAML 里硬编码的 JWT secret 默认值;轮换 `.env` 中已暴露的 DB 密码 / JWT secret。
- **TLS**:`.env` 的 `sslmode=require` 升级为 `verify-full`(校验服务器证书,防中间人)。
- **H2 连接池统一** / **M1 合并迁移目录** / **M3 CI 全量重放校验**。

> 边界:以上均为后续步骤,**本手册只做“导出快照”这一件事**。
