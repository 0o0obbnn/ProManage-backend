---
kind: 参考
status: 当前
updated: 2026-05-26
---

# ProManage API 版本管理与开放 API 策略

> 编写依据：`docs/01-requirements/新增功能清单_2026-05.md` F-105  
> 关联：`docs/04-api/openapi.yaml`、`docs/02-architecture/开放平台与集成中心.md`

---

## 一、为什么需要本文档

现有 `openapi.yaml` 是当前内部 API 快照，缺少：
- 版本演进策略（如何破坏性变更而不打挂客户）
- 内部 vs 公开 API 的区分
- 弃用与下线流程
- 多版本并存机制（v1 / v2 共存）

为商业化与开放平台（F-105）做基线。

---

## 二、API 分层

| 层 | 路径前缀 | 用途 | 稳定性 |
|---|---|---|---|
| 公开 API | `/api/v1/...` | 外部 ISV、自动化集成 | 严格向后兼容 |
| 内部 API | `/internal/...` | Web 前端、移动 App | 可随时调整 |
| 管理 API | `/admin/...` | 超管/运维工具 | 内部协议 |
| 实验 API | `/experimental/...` | 预览特性 | 无保证，可随时变 |

**当前状态**：项目所有端点统一在 `/api/...`，未做分层。Phase 12 起按此分层重构。

---

## 三、公开 API 的稳定性契约

### 兼容性原则（不打破客户）
- 新增字段：允许
- 新增端点：允许
- 新增可选请求参数：允许
- 重命名字段：禁止（必须新增 + 旧字段保留 + 弃用标记）
- 删除字段：禁止（必须先标弃用 ≥ 1 版本周期）
- 修改字段类型：禁止（必须新端点 v2）
- 修改状态码语义：禁止

### 版本演进
- 仅在破坏性变更时升 v2、v3
- 同时维护至少最近两个版本
- 弃用周期：标记 → 6 个月响应头警告 → 12 个月后下线
- 弃用响应头：
  ```
  Deprecation: true
  Sunset: Wed, 01 Jun 2027 00:00:00 GMT
  Link: <https://docs.../v2>; rel="successor-version"
  ```

---

## 四、契约测试

- 使用 `springdoc-openapi` 自动生成 `openapi.json`
- CI 步骤：将新生成的 spec 与 `docs/04-api/openapi-v1.yaml` 对比
- 检测破坏性变更：`openapi-diff` 工具，发现 BREAKING 时阻止合并
- 公开端点必须 100% 有契约测试（Pact / Spring Cloud Contract）

---

## 五、Open API 文档站

- Swagger UI：`/docs/api/v1` 公开访问
- Redoc：`/docs/api/redoc/v1` 离线文档生成
- 首页：快速入门 + 鉴权说明 + 速率限制 + SDK 下载

### 鉴权说明（与 F-105 对齐）
- `Authorization: Bearer pmt_<token>`
- `X-Organization-ID: <id>`
- scope 列表（`docs:read` 等）
- 限流响应头：`X-RateLimit-Limit / Remaining / Reset`

---

## 六、错误码扩展（在现有 `错误码规范.md` 基础上）

| 类型 | 码段 | 示例 |
|---|---|---|
| 通用 | 1xxxx | 10001 参数错误 |
| 鉴权 | 2xxxx | 20001 token 无效，20002 scope 不足 |
| 业务 | 3xxxx | 30001 项目不存在 |
| 集成 | 4xxxx | 40001 webhook 验签失败 |
| 限流 | 5xxxx | 50001 token rate limit，50002 组织配额耗尽 |
| 系统 | 9xxxx | 99999 internal error |

公开 API 错误响应必须包含 `error_code` + `message` + `trace_id`。

---

## 七、SDK 与示例

- Java SDK（Phase 13）
- TypeScript SDK
- Python SDK
- Postman collection 自动维护
- 示例项目（hello-world、webhook 接收、批量导入）

---

## 八、API 演进示例

### 场景：DocumentResponse 字段重命名 `title` → `name`
1. v1 响应同时返回 `title` 和 `name`，标 `title` 为 deprecated
2. 文档站说明 "Will be removed on 2027-01-01"
3. 客户在弃用周期内迁移
4. v2 中只返回 `name`
5. v1 持续维护到 sunset 日

---

## 九、与其他文档的关系
- 现状评估 → `docs/00-product/项目现状评估_2026-05.md`
- F-105 → `docs/01-requirements/新增功能清单_2026-05.md`
- 开放平台 → `docs/02-architecture/开放平台与集成中心.md`
- 既有 OpenAPI → `docs/04-api/openapi.yaml`
- 错误码 → `docs/04-api/错误码规范.md`
- 接口权限 → `docs/04-api/接口权限说明.md`
