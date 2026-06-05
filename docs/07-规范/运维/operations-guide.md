---
kind: 参考
status: 当前
updated: 2026-05-10
---

# ProManage Backend 运维文档

**创建日期**: 2026-05-10

---

## 📊 监控指标

### 应用健康检查

```bash
# 健康检查端点
curl http://localhost:8080/actuator/health

# 详细健康信息
curl http://localhost:8080/actuator/health
```

### Prometheus Metrics

```bash
# 查看所有指标
curl http://localhost:8080actuator/prometheus

# 查看特定指标
curl http://localhost:8080/actuator/metrics/jvm.memory.used
```

### 关键指标

| 指标 | 端点 | 告警阈值 |
|------|------|---------|
| API 响应时间 P95 | api_response_time_seconds | > 500ms |
| 错误率 | api_requests_total | > 1% |
| JVM 堆内存使用 | jvm_memory_used_bytes | > 80% |
| GC 时间 | jvm_gc_pause_seconds | > 1s |
| 数据库连接池 | hikaricp_connections_active | > 80% |
| 缓存命中率 | cache_hits / (cache_hits + cache_misses) | < 70% |

---

## 🚨 告警配置

### Grafana 告警规则

```yaml
# alerting.yml
groups:
  - name: api_alerts
    rules:
      - alert: HighErrorRate
        expr: rate(api_requests_total{status="error"}[5m]) / rate(api_requests_total[5m]) > 0.01
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "API error rate too high"
          description: "Error rate is {{ $value | humanizePercentage }} for the last 5 minutes"

      - alert: SlowAPIResponse
        expr: histogram_quantile(0.95, api_response_time_seconds_bucket) > 0.5
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "API response time too slow"
          description: "P95 response time is {{ $value }}s"

      - alert: HighMemoryUsage
        expr: jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"} > 0.8
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "JVM heap memory usage too high"
          description: "Heap memory usage is {{ $value | humanizePercentage }}"
```

---

## 🔍 日志管理

### 日志级别配置

```yaml
# application-prod.yml
logging:
  level:
    root: INFO
    com.promanage: DEBUG
    org.springframework.web: INFO
    org.springframework.security: DEBUG
    org.hibernate.SQL: DEBUG
    com.baomidou.mybatisplus: DEBUG
```

### 日志聚合

建议使用 ELK Stack 或 Loki 进行日志聚合：

```bash
# Loki 配置示例
loki:
  url: http://loki:3100/loki/api/v1/push
```

---

## 🔧 常见问题排查

### 1. 应用无法启动

**症状**: 容器立即退出

**排查步骤**:
```bash
# 查看应用日志
docker-compose logs app

# 检查依赖服务
docker-compose ps

# 检查数据库连接
docker-compose exec app curl -f http://postgres:5432/
```

### 2. 数据库连接失败

**症状**: HikariCP 连接池错误

**排查步骤**:
```bash
# 检查 PostgreSQL 状态
docker-compose exec postgres pg_isready -U promanage

# 检查连接数
docker-compose exec postgres psql -U promanage -c "SELECT count(*) FROM pg_stat_activity;"

# 查看连接池配置
docker-compose exec app cat /app/application-prod.yml | grep -A 10 hikari
```

### 3. 内存不足

**症状**: OOM Kill

**排查步骤**:
```bash
# 查看容器内存使用
docker stats

# 调整 JVM 内存
# 在 docker-compose.yml 中添加:
environment:
  - JAVA_OPTS=-Xmx2g -Xms2g
```

### 4. 缓存未命中

**症状**: 缓存命中率低

**排查步骤**:
```bash
# 查看缓存统计
curl http://localhost:8080/actuator/metrics/cache*

# 检查 Redis 状态
docker-compose exec redis redis-cli INFO stats
```

### 5. Elasticsearch 连接失败

**症状**: 搜索功能异常

**排查步骤**:
```bash
# 检查 Elasticsearch 健康状态
curl http://localhost:9200/_cluster/health

# 查看索引状态
curl http://localhost:9200/_cat/indices?v
```

---

## 🔄 部署流程

### 1. 备份数据

```bash
# 备份 PostgreSQL
docker-compose exec postgres pg_dump -U promanage promanage > backup_$(date +%Y%m%d).sql

# 备份 MinIO
docker exec minio mc mirror minio /backup/promanage-$(date +%Y%m%d)
```

### 2. 拉灰度策略

```bash
# 部署新版本
docker-compose pull
docker-compose up -d

# 监控关键指标
# - 错误率
# - 响应时间
# - 资源使用
```

### 3. 回滚

```bash
# 回滚到上一版本
docker-compose down
docker-compose pull promanage-backend:<previous-version>
docker-compose up -d
```

---

## 📈 容量规划

### 垂直扩容

```yaml
# 增加应用实例
services:
  app:
    deploy:
      replicas: 3
```

### 水平扩容

```bash
# 增加服务资源
docker-compose up -d --scale app=3
```

---

## 🔐 安全检查清单

- [ ] 数据库密码使用强密码
- [ ] JWT Secret 已更换
- [ ] 禁用 Actuator 敏感端点
- [ ] 配置 CORS 白名单
- [ ] 启用 HTTPS
- [ ] 定期更新依赖
- [ ] 配置防火墙规则
- [ ] 启用审计日志

---

**运维文档创建人**: Sisyphus
**最后更新**: 2026-05-10
