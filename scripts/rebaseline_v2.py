#!/usr/bin/env python3
"""C1 helper: generate and verify the idempotent V2.0.0 PG baseline. Zero install (stdlib only).

Run from promanage-backend/:
  python3 scripts/rebaseline_v2.py gen      # build db/migration/V2.0.0__baseline.sql from the snapshot
  python3 scripts/rebaseline_v2.py verify   # prove it against the LIVE DB, fully rolled back (no mutation)

`gen` is offline (pure file transform). `verify` connects via the session pooler (creds from .env),
runs everything inside transactions it ROLLS BACK, so the live database is never changed.
"""
import sys, os, re, socket, ssl, struct, hashlib, hmac, base64

SNAPSHOT = "db/snapshots/supabase_public_schema_2026-06-10.sql"
BASELINE = "promanage-service/src/main/resources/db/migration/V2.0.0__baseline.sql"
SKIP = "flyway_schema_history"   # Flyway-managed; never in the baseline


# ---------------------------------------------------------------- gen
def transform(snapshot_text):
    lines = snapshot_text.splitlines()
    sequences, tables, cons_nonfk, cons_fk, indexes, comments = [], [], [], [], [], []
    i, n = 0, len(lines)
    while i < n:
        line = lines[i]; s = line.strip()
        if s.startswith("CREATE SEQUENCE IF NOT EXISTS"):
            sequences.append(line); i += 1; continue
        if s.startswith("CREATE TABLE public."):
            m = re.match(r"CREATE TABLE public\.(\w+)\s*\(", s); name = m.group(1) if m else None
            block = [line]; j = i + 1
            while j < n and lines[j].strip() != ");":
                block.append(lines[j]); j += 1
            if j < n: block.append(lines[j])
            i = j + 1
            if name == SKIP: continue
            block[0] = block[0].replace("CREATE TABLE public.", "CREATE TABLE IF NOT EXISTS public.", 1)
            tables.append("\n".join(block)); continue
        if s.startswith("ALTER TABLE public.") and "ADD CONSTRAINT" in s:
            if SKIP in s: i += 1; continue
            m = re.match(r"ALTER TABLE (public\.\w+) ADD CONSTRAINT (\w+) (.*);\s*$", s)
            if m:
                tbl, cname, cdef = m.group(1), m.group(2), m.group(3)
                # name-based existence guard catches every type (incl. existing PRIMARY KEY -> avoids 42P16)
                stmt = ("DO $mig$ BEGIN\n"
                        f"  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = '{cname}' AND conrelid = '{tbl}'::regclass) THEN\n"
                        f"    ALTER TABLE {tbl} ADD CONSTRAINT {cname} {cdef};\n"
                        "  END IF;\nEND $mig$;")
                (cons_fk if "FOREIGN KEY" in cdef else cons_nonfk).append(stmt)
            i += 1; continue
        if s.startswith("CREATE INDEX ") or s.startswith("CREATE UNIQUE INDEX "):
            if SKIP in s: i += 1; continue
            indexes.append(line.replace("CREATE INDEX ", "CREATE INDEX IF NOT EXISTS ", 1)
                               .replace("CREATE UNIQUE INDEX ", "CREATE UNIQUE INDEX IF NOT EXISTS ", 1))
            i += 1; continue
        if s.startswith("COMMENT ON"):
            comments.append(line); i += 1; continue
        i += 1   # drop original header / blank / section-comment lines
    out = [
        "-- V2.0.0 baseline — idempotent PostgreSQL schema, squashed from cumulative migrations through 1.1.9",
        "-- source: promanage Supabase project xtzvxjvhvfmaghrznqli (PostgreSQL 17.6), generated 2026-06-10",
        "-- derived from db/snapshots/supabase_public_schema_2026-06-10.sql; excludes Flyway's own schema-history table (Flyway manages it)",
        "-- idempotent: each object guarded -> safe no-op on the existing DB, full build on a fresh DB",
        "-- ordering: sequences -> tables -> PK/UNIQUE/CHECK -> FOREIGN KEY -> indexes -> comments",
        "",
        "-- ===== sequences =====", *sequences, "",
        "-- ===== tables =====", *tables, "",
        "-- ===== constraints: primary key / unique / check =====", *cons_nonfk, "",
        "-- ===== constraints: foreign keys (added after all PK/UNIQUE exist) =====", *cons_fk, "",
        "-- ===== indexes =====", *indexes, "",
        "-- ===== comments =====", *comments, "",
    ]
    return "\n".join(out) + "\n"


def gen():
    txt = transform(open(SNAPSHOT, encoding="utf-8").read())
    os.makedirs(os.path.dirname(BASELINE), exist_ok=True)
    open(BASELINE, "w", encoding="utf-8").write(txt)
    print("WROTE", BASELINE)
    print("  CREATE TABLE IF NOT EXISTS :", txt.count("CREATE TABLE IF NOT EXISTS public."),
          "(expect 33 = 34 live tables minus Flyway's own history table)")
    print("  constraint guards (DO $mig$):", txt.count("DO $mig$"))
    print("  of which FOREIGN KEY       :", txt.count("FOREIGN KEY"))
    print("  INDEX IF NOT EXISTS        :", txt.count("INDEX IF NOT EXISTS"))
    print("  CREATE SEQUENCE IF NOT EXIST:", txt.count("CREATE SEQUENCE IF NOT EXISTS"))
    print("  COMMENT ON                 :", txt.count("COMMENT ON"))
    print("  flyway_schema_history refs (want 0):", txt.count("flyway_schema_history"))


# ---------------------------------------------------------------- pg client (raw protocol, TLS verified)
def connect():
    env = {}
    for line in open(".env", encoding="utf-8"):
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1); env[k.strip()] = v.strip()
    pw = env["DB_PASSWORD"]; ref = "xtzvxjvhvfmaghrznqli"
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
    ctx = ssl.create_default_context()
    try:
        import certifi; ctx.load_verify_locations(certifi.where())
    except (ImportError, OSError):
        pass  # certifi 缺失或 CA 文件不可读时，回退 ssl 默认系统信任链
    if os.environ.get("ALLOW_INSECURE_TLS") == "1":
        ctx.check_hostname = False; ctx.verify_mode = ssl.CERT_NONE
        print("  [warn] TLS verification disabled (ALLOW_INSECURE_TLS=1)")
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
    return s, recv_msg


def run_query(s, recv_msg, sql):
    """Send one simple-query (may contain many statements). Return (rows, error_or_None)."""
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
            f = {chr(x[0]): x[1:].decode("utf-8", "replace") for x in data.split(b"\x00") if x}
            err = f"{f.get('C')}: {f.get('M')}"
        elif t == b"Z":
            break
    return rows, err


def verify():
    baseline = open(BASELINE, encoding="utf-8").read()
    s, recv_msg = connect()

    print("== Test A: validity + idempotency on live public (rolled back, zero mutation) ==")
    rows, err = run_query(s, recv_msg, "BEGIN;\n" + baseline + "\nROLLBACK;")
    # ensure we are not left in an aborted txn
    run_query(s, recv_msg, "ROLLBACK;")
    if err:
        print("  FAIL ->", err)
    else:
        print("  PASS -> baseline executed cleanly against existing schema, then rolled back (no changes).")

    print("== Test B: fresh build in throwaway schema _probe (rolled back) ==")
    probe = baseline.replace("public.", "_probe.")
    sql = ("BEGIN;\nDROP SCHEMA IF EXISTS _probe CASCADE;\nCREATE SCHEMA _probe;\n"
           "SET LOCAL search_path TO _probe;\n" + probe +
           "\nSELECT (SELECT count(*) FROM information_schema.tables WHERE table_schema='_probe'),"
           " (SELECT count(*) FROM pg_constraint c JOIN pg_namespace n ON n.oid=c.connamespace WHERE n.nspname='_probe'),"
           " (SELECT count(*) FROM pg_indexes WHERE schemaname='_probe');\nROLLBACK;")
    rows, err = run_query(s, recv_msg, sql)
    run_query(s, recv_msg, "ROLLBACK;")
    if err:
        print("  FAIL ->", err)
    elif rows:
        t, c, idx = rows[-1]
        print(f"  PASS -> fresh build OK: tables={t} (expect 33), constraints={c}, indexes={idx}; schema dropped on rollback.")
    else:
        print("  ??? no count returned")
    s.close()


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else ""
    if cmd == "gen": gen()
    elif cmd == "verify": verify()
    else: print(__doc__)
