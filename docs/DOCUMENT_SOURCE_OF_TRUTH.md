---
kind: 参考
status: 当前
updated: 2026-06-05
role: canonical
authority: shared
---

# ProManage 文档单一事实源规则

> ⚠️ 本文件在 `promanage-backend/docs/` 与 `promanage-frontend/docs/` **两仓同步维护**，内容须保持一致；修改任一份后请同步另一份。

适用范围：`promanage-backend/docs` 与 `promanage-frontend/docs`。

## 目标

避免同一主题多份当前文档并行维护。治理单位是“主题”，不是目录：每个目录可以有多个职责正交的当前文档，但同一主题、同一受众、同一决策用途只能有一份 `role: canonical`。

目录 `README.md` 使用 `role: entrypoint`，只负责消费顺序、权威边界和归档入口，不能替代内容整合，也不能覆盖 canonical 文档或机器契约。

## 权威来源矩阵

| 生命周期层 | 权威仓库 | 权威路径 | frontend 侧定位 |
|---|---|---|---|
| 00 产品 | backend | `promanage-backend/docs/00-产品/产品定义与现状.md` | 只维护 `00-产品/产品执行口径.md`，记录前端页面、交互、埋点影响 |
| 01 需求 | backend | `promanage-backend/docs/01-需求/` | 可保留前端可开发切片和页面映射 |
| 02 架构 | backend + frontend | 各自 `docs/02-架构/` | backend 维护服务端和共享架构，frontend 维护前端架构和 ADR |
| 03 数据库 | backend | `promanage-backend/docs/03-数据库/` | 只维护 `03-数据库/数据模型映射说明.md` |
| 04 接口 | backend | `promanage-backend/docs/04-接口/` | 只维护 `04-接口/API集成规范.md` |
| 05 设计 | frontend | `promanage-frontend/docs/05-设计/` | 前端主责，UIUX 当前事实源为 `UIUX/UIUX设计规范.md` |
| 06 测试 | backend + frontend | 各自 `docs/06-测试/` | 后端主责契约/服务/性能，前端主责 UI/E2E/验收 |
| 07 规范/规则 | backend + frontend | 各自 `docs/07-*` | 分仓治理 |

## 冲突处理

1. frontend 文档与 backend 权威文档冲突时，以 backend 为准。
2. frontend 不复制 backend 产品、数据库、API 权威全文。
3. frontend 新增需求、页面、接口调用或数据映射时，必须能追溯到 backend PRD、API、数据库或明确 issue。
4. 如果 backend 权威文档缺失，frontend 可临时标注“待后端回填”，但不能沉淀成平行事实源。

## 合并优先规则

同主题文档满足以下任一条件时，应合并为一个当前主文档：

- 同一生命周期层、同一受众、同一决策用途。
- 文件名体现 `Part`、`Continue`、`Final`、`Summary` 等版本噪声。
- 多份文档分别描述同一主题的愿景、角色、指标、竞品或规范。
- frontend 中存在 backend 权威内容的镜像。

历史报告、截图、原型和一次性计划不强行合入当前主文档；只提炼仍有效的结论进入当前主文档，原件进入 `archive/`。

## 文档角色

| role | 用途 |
|---|---|
| `canonical` | 某一明确主题的当前事实源 |
| `entrypoint` | 目录入口和消费顺序，不承载完整事实 |
| `derived` | 从上游事实源提炼的执行切片，不覆盖上游 |
| `appendix` | ER、SQL、ADR、测试用例等独立工件 |
| `history` | 历史证据，不参与当前决策 |

机器可读工件优先：`openapi.yaml` 是 API 契约事实源，Flyway migration 是数据库演进事实源，Markdown 只做解释和导航。

## 维护动作

1. 大版本迭代前执行一次 SoT 检查：路径、主文档、更新时间、冲突和断链。
2. 新增当前文档必须带 `kind/status/updated` frontmatter。
3. 历史归档目录中的文档默认不进入当前决策，除非被当前主文档明确引用。
4. 删除或归档文档前，先确认其有效内容已被主文档吸收或已不再有项目价值。
5. `archive/` 下文档不得标记为 `status: 当前`；历史材料如需引用，必须由当前文档明确说明引用范围。
