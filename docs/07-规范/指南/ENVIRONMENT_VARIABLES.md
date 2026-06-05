---
kind: 参考
status: 当前
updated: 2026-05-09
---

# ProManage Backend Environment Variables

本文件用于集中说明后端启动所需环境变量，便于部署和安全审计。

## 必填项

```bash
# Database
DB_URL=jdbc:postgresql://localhost:5432/promanage
DB_USERNAME=postgres
DB_PASSWORD=replace-with-strong-password

# JWT
JWT_SECRET=replace-with-a-random-32-plus-char-secret
JWT_EXPIRATION=86400000
JWT_REFRESH_EXPIRATION=604800000
```

## 推荐配置

```bash
# Redis
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=

# CORS
CORS_ORIGINS=http://localhost:3000,http://localhost:5173

# Service
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=dev
RATE_LIMIT_ENABLED=true
```

## 可选项

```bash
# Mail
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=

# Druid
DRUID_USERNAME=admin
DRUID_PASSWORD=replace-with-strong-password
```

## 安全要求

- `JWT_SECRET` 必须至少 32 字符，且不能使用默认示例值。
- 不要将真实凭证提交到仓库；请通过本地 `.env`、CI Secret 或部署平台 Secret 注入。
- 生产环境必须覆盖 `DB_PASSWORD`、`JWT_SECRET`、`CORS_ORIGINS`。
- 建议按环境分离密钥（dev/staging/prod 不复用）。
