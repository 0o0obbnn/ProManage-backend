# Step 2 运行手册:C1 重做 PG 基线 + H1 统一 Flyway(Option A)

> 由你本地执行(AI 侧 Bash 仍被平台分类器故障挡住)。全部在 `promanage-backend/` 下运行。
> **严格按顺序;第 2 步两项验证不通过,不要继续 3 步之后。** 对线上库零副作用(验证全程事务回滚)。

计划详见 `~/.claude/plans/tranquil-chasing-globe.md`。本步把第一步的快照变成幂等的 `V2.0.0__baseline.sql`,归档老的 MySQL 方言迁移,统一 PG 档 Flyway,并把 dev/test 的 H2 与 `db/migration` 解耦。

---

## 1) 生成 V2.0.0 基线(离线,纯文件变换)
```bash
cd /Users/liuyibin/project/promanage/promanage-backend
python3 scripts/rebaseline_v2.py gen
```
期望:`CREATE TABLE IF NOT EXISTS = 33`(34 减去 Flyway 自管的 history 表)、`DO $mig$ constraints` 与索引若干、`flyway_schema_history refs = 0`。
产物:`promanage-service/src/main/resources/db/migration/V2.0.0__baseline.sql`。

## 2) 验证(连线上,全程 ROLLBACK,不改任何数据)——**闸门**
```bash
python3 scripts/rebaseline_v2.py verify
```
通过标准(两项都要):
- **Test A**:`PASS -> baseline executed cleanly ... rolled back`(证明纯 PG 合法 + 对既有库幂等 + 安全)。
- **Test B**:`PASS -> fresh build OK: tables=33 ...`(证明能从零重放)。
- 本机代理在拦 TLS(证书链含自签),普通校验必失败 → 本环境直接用 `ALLOW_INSECURE_TLS=1 python3 scripts/rebaseline_v2.py verify`(是你自己的代理在做 MITM,本地这步可接受)。
- **任一 FAIL → 停,把输出贴我**,不要进行第 3 步。

## 3) 归档老迁移(移出 classpath)
```bash
mkdir -p db/archive/v1-migrations
mv promanage-service/src/main/resources/db/migration/V1.*.sql db/archive/v1-migrations/
mv promanage-api/src/main/resources/db/migration/V1.1.0__*.sql db/archive/v1-migrations/
mv promanage-api/src/main/resources/db/migration/U1.1.0__*.sql db/archive/v1-migrations/
ls promanage-service/src/main/resources/db/migration/   # 期望仅: V2.0.0__baseline.sql
ls promanage-api/src/main/resources/db/migration/        # 期望: 空
ls db/archive/v1-migrations/ | wc -l                     # 期望: 40 (39 迁移 + U1.1.0)
```

## 4) 统一/解耦 Flyway 配置(5 个文件)

**(a) `promanage-api/src/main/resources/application.yml`** — base 默认 H2,关闭 Flyway。把 `# Flyway配置` 整块替换为:
```yaml
  # Flyway配置（base 默认数据源是 H2 → 关闭；PG 档各自显式开启）
  flyway:
    enabled: false
```

**(b) `promanage-api/src/main/resources/application-dev.yml`** — dev 用 H2 + `spring.sql.init` bootstrap,关闭 Flyway。把 `# Flyway Database Migration Configuration` 整块替换为:
```yaml
  # Flyway 关闭：dev 用 H2，schema 由下方 spring.sql.init 的 dev-auth-bootstrap.sql 构建
  flyway:
    enabled: false
```
(保留同文件已有的 `spring.sql.init.*` 不动。)

**(c) `promanage-api/src/main/resources/application-integration.yml`** — `flyway:` 块替换为:
```yaml
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
    baseline-version: 2.0.0
    validate-on-migrate: true
    out-of-order: false
    clean-disabled: true
    ignore-migration-patterns: "*:missing"   # 容忍已归档的 1.0.26–1.1.9（线上 history 仍引用）
```

**(d) `promanage-api/src/main/resources/application-prod.yml`** — `flyway:` 块改 3 处(`baseline-on-migrate: true`、`baseline-version: 2.0.0`、新增 `ignore-migration-patterns: "*:missing"`),其余(table/encoding/placeholders)保留:
```yaml
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
    baseline-version: 2.0.0
    validate-on-migrate: true
    out-of-order: false
    clean-disabled: true
    ignore-migration-patterns: "*:missing"
    table: flyway_schema_history
    encoding: UTF-8
    placeholder-replacement: true
    placeholders:
      database: ${DB_NAME:promanage}
```

**(e) `promanage-service/src/test/resources/application.yml`** — 解耦,改 `flyway:` 块为:
```yaml
  flyway:
    enabled: true
    locations: classpath:db/test-migration
    clean-disabled: false
    baseline-on-migrate: false
```
> 若第 5 步 service 测试因 `db/test-migration` schema 不全而失败,则改成 `enabled: false`(测试改由自带 bootstrap/`@Sql` 建表),再跑一次。

## 5) 测试不回归
```bash
mvn -q test -pl promanage-service     # service 解耦后仍全绿
mvn -q test                           # 全量单元/切片测试
```

## 6) 集成端到端(真正让 Flyway 跑到线上库)
```bash
set -a; source .env; set +a
mvn test -Pintegration-tests
```
期望:Flyway 校验通过(`ignore-migration-patterns` 容忍归档项)、`V2.0.0` 作为幂等 no-op 记入 history、应用启动、集成用例通过。

## 7) 复核线上 history(可选)
```bash
python3 - <<'PY'
import scripts.rebaseline_v2 as r
s, recv = r.connect()
rows, err = r.run_query(s, recv, "SELECT version, success FROM public.flyway_schema_history ORDER BY installed_rank")
print("err:", err)
for v in rows: print(v)
s.close()
PY
```
期望:末尾出现 `['2.0.0','t']`,其余行不变;34 表数量不变。

---

## 回滚(任何一步出问题)
- 还没动 history:`mv db/archive/v1-migrations/*.sql` 移回原位、还原 5 个配置、删 `V2.0.0__baseline.sql`。
- 若 `2.0.0` 已记入线上 history 且想撤:`DELETE FROM public.flyway_schema_history WHERE version='2.0.0';`(它本就是 no-op,删了无副作用)。
- 第一步的快照 `db/snapshots/...sql` 始终是兜底权威备份。

## 跑完贴我
把第 1、2、5、6、7 步的输出贴回来,我核对(尤其 Test A/B PASS、`mvn test -Pintegration-tests` 绿、history 末尾 2.0.0)。任一步红就停在那里贴我。
