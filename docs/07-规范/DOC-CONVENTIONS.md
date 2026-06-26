---
kind: 参考
status: 当前
updated: 2026-06-04
role: canonical
authority: backend
---

# 📐 ProManage 文档约定

> 这套约定描述 frontmatter 元数据规范。真相源仍是各仓库 `docs/`；本库只是视图层。
> ⚠️ 待办：把本约定镜像进各仓 `docs/README`，让只在仓库里工作的同事也能看到。

## Frontmatter 字段

```yaml
---
kind: 工作            # 必填  工作=工作项 | 参考=参考文档
status: <见下>         # 必填
type: 功能             # 可选（仅工作项）功能|缺陷|重构|杂务|文档
updated: 2026-06-04   # 可选  YYYY-MM-DD，用于陈旧巡检
role: canonical       # 可选（参考文档）见下方角色词表
authority: backend    # 可选  backend|frontend-vue|frontend-react|workspace|shared
source: <path>        # 可选（derived）上游事实源
superseded_by: <path> # 可选（已废弃）替代文档
---
```

## 参考文档角色词表

| role | 含义 |
|---|---|
| `canonical` | 某一明确主题的当前事实源 |
| `entrypoint` | 目录入口、消费顺序和权威路由 |
| `derived` | 从上游事实源提炼的执行切片 |
| `appendix` | ER、SQL、ADR、用例等独立工件 |
| `history` | 历史证据，不参与当前决策 |

`canonical` 按主题唯一，不按目录唯一。`README.md` 通常是 `entrypoint`，不能仅靠索引替代同主题内容合并。

## 状态词表

### 工作项（计划 / 任务 / 未来的 openspec changes）

| status | 含义 | 触发的动作 |
|---|---|---|
| `待办` | 就绪未开始 | 待排期 / 认领 |
| `进行中` | 进行中 | 有人在做 |
| `评审中` | 代码完成、待评审/验收 | 需要 reviewer / QA |
| `受阻` | 受阻 | 需要解阻（依赖/决策/外部） |
| `完成` | 已验收 / 合并 | 终态 |
| `已取消` | 放弃 / 不做 | 终态（看板默认隐藏） |

看板列序：`待办 → 进行中 → 评审中 → 受阻 → 完成`。

### 参考文档（00–07 编号目录、架构决策 等）

| status | 含义 |
|---|---|
| `草稿` | 编写中，非权威 |
| `当前` | 权威，当前真相源 |
| `已废弃` | 已被取代 / 过时 |

## 两级状态说明

- frontmatter 的 `status` = **整篇文档 / 工作项**的状态。
- plan 正文表格里逐行子任务的状态**保持原样**，不拆成文件。

## 看板用法

- [[work.base]] 是工作项看板，按 `status` 分列：`待办 → 进行中 → 评审中 → 受阻 → 完成`。
- [[docs.base]] 是参考文档健康看板，按 `status` 分列：`草稿 → 当前 → 已废弃`。
- 在看板中拖卡片会直接改对应文档的 frontmatter；因为 `backend-docs/`、`frontend-docs/` 是软链接，这等价于修改原仓库文档。
- 看板排序使用插件维护的 `kanban_order` 字段；这是视图层元数据，不代表业务优先级。

## 新建文档

用 Templater 模板 `_模板/doc.md`（需在 Templater 设置里把模板文件夹指向 `_模板`），新建即带 frontmatter。

## 回填现状（2026-06-04）

- 已回填：`00–07` 编号目录 + 架构决策（参考，默认 `当前`）；`计划/` + `任务/`（工作项）。
- 工作项的 `status` 由复选框/状态格**启发式推断的种子值**——请看板上拖动校正。
- 未回填：`archive/`(88) `报告/` `reviews/` 等历史产物，视图里默认排除。
