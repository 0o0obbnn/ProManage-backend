#!/usr/bin/env python3
# 零安装:用原始 Postgres 协议 (SCRAM-SHA-256) + 简单查询协议,从 pg_catalog 重建 public schema DDL。
# 仅依赖 Python 3 标准库。运行目录:promanage-backend/(脚本会读取 ./.env)。
# 用法:  cd promanage-backend && python3 scripts/export_schema_reconstruct.py
# 说明见同目录 STEP1-export-supabase-schema.md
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
except (ImportError, OSError):
    pass  # certifi 缺失或 CA 文件不可读时，回退 ssl 默认系统信任链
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

rows = q("SELECT t.typname,e.enumlabel FROM pg_type t JOIN pg_enum e ON e.enumtypid=t.oid "
         "JOIN pg_namespace n ON n.oid=t.typnamespace WHERE n.nspname='public' ORDER BY t.typname,e.enumsortorder")
enums = OrderedDict()
for tn, lbl in rows: enums.setdefault(tn, []).append(lbl)
if enums:
    out.append("-- ===== ENUM types =====")
    for tn, labels in enums.items():
        out.append(f"CREATE TYPE public.{tn} AS ENUM (" + ", ".join("'" + esc(l) + "'" for l in labels) + ");")
    out.append("")

rows = q("SELECT sequencename,data_type,start_value,increment_by,min_value,max_value "
         "FROM pg_sequences WHERE schemaname='public' ORDER BY sequencename")
if rows:
    out.append("-- ===== sequences =====")
    for name, dt, start, inc, mn, mx in rows:
        out.append(f"CREATE SEQUENCE IF NOT EXISTS public.{name} AS {dt} "
                   f"START WITH {start} INCREMENT BY {inc} MINVALUE {mn} MAXVALUE {mx};")
    out.append("")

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

rows = q("""SELECT c.relname,con.conname,pg_get_constraintdef(con.oid),con.contype
 FROM pg_constraint con JOIN pg_class c ON c.oid=con.conrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND con.contype IN ('p','u','c','f')
 ORDER BY c.relname, CASE con.contype WHEN 'p' THEN 0 WHEN 'u' THEN 1 WHEN 'c' THEN 2 ELSE 3 END, con.conname""")
if rows:
    out.append("-- ===== constraints =====")
    for relname, conname, cdef, ctype in rows:
        out.append(f"ALTER TABLE public.{relname} ADD CONSTRAINT {conname} {cdef};")
    out.append("")

rows = q("""SELECT pg_get_indexdef(i.oid) FROM pg_index x JOIN pg_class i ON i.oid=x.indexrelid
 JOIN pg_class c ON c.oid=x.indrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND NOT x.indisprimary
 AND NOT EXISTS (SELECT 1 FROM pg_constraint con WHERE con.conindid=i.oid)
 ORDER BY c.relname,i.relname""")
if rows:
    out.append("-- ===== indexes =====")
    for (idef,) in rows: out.append(idef + ";")
    out.append("")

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

txt = open(path, encoding="utf-8").read()
print("WROTE:", path)
print("lines:", txt.count("\n"), "| bytes:", len(txt))
print("CREATE TABLE:", txt.count("CREATE TABLE public."), "(expect ~34)")
print("ADD CONSTRAINT:", txt.count("ADD CONSTRAINT"))
print("CREATE INDEX:", txt.count("CREATE INDEX") + txt.count("CREATE UNIQUE INDEX"))
print("CREATE SEQUENCE:", txt.count("CREATE SEQUENCE"))
print("key tables:", [t for t in ("tb_user", "tb_project", "tb_task", "organizations", "flyway_schema_history")
                      if f"CREATE TABLE public.{t} " in txt])
print("mysql-isms (want 0):", sum(txt.upper().count(x) for x in ("AUTO_INCREMENT", "ENGINE=INNODB")))
print("password leak (must be 0):", txt.count(pw))
print("---- first 18 lines ----")
print("\n".join(txt.splitlines()[:18]))
