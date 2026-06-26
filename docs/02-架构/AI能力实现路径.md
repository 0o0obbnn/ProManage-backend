---
kind: 参考
status: 当前
updated: 2026-06-18
role: canonical
authority: backend
---

# ProManage AI 能力实现路径

> 编写依据：`docs/00-产品/产品定义与现状.md` 第二节 A 表
> 历史来源：`docs/archive/合并来源/2026-06-18-架构/`
> 需求来源：`docs/01-需求/PRD-智能项目管理系统.md`

---

## 一、为什么需要本文档

历史 LLM 路线图描述了 5 个 Agent（变更影响 / 搜索推荐 / 通知优化 / 文档摘要 / 智能推荐），并给出了 `OpenAI API` 配置示例。但代码层无任何 LLM 引入：

- `pom.xml` 未引入 `spring-ai`、`langchain4j`、`openai-java`
- 全代码库无 `OpenAI`、`Anthropic`、`embedding`、`@AiService` 关键词
- `ChangeRequestImpactAnalyzer` 是基于关键词 + ES 查询的启发式实现

这种"宣传 vs 实现"的差距如果继续放任，会损害产品诚信。本文档将"AI"拆为**两条独立可演进的轨道**，并明确每条轨道的范围、依赖与切换条件。

---

## 二、两轨模型

```
                AI 能力
                  │
          ┌───────┴───────┐
          │               │
    Track A：启发式       Track B：LLM 增强
    （当前/默认）         （可选/按需）
          │               │
   关键词 + ES + 规则    嵌入向量 + LLM 调用
          │               │
   已部分落地           待引入
   零外部依赖           需 API key + 预算
   可解释性强           黑盒、需缓存与降级
```

### Track A：启发式（当前默认）
- 优势：无外部依赖，可解释，零成本
- 局限：意图理解弱，泛化能力差
- 范围：变更影响推荐、文档关系、相似搜索（lexical）

### Track B：LLM 增强（可选启用）
- 优势：意图理解强，能处理自然语言，能生成摘要 / 测试草稿
- 风险：API 成本、延迟、幻觉、合规
- 范围：自然语言搜索、文档摘要、变更风险打分、测试用例起草、任务自动估时

---

## 三、Track A 当前落地详情

当前影响分析采用确定性启发式规则，而不是语义 LLM：

1. 从变更标题、描述和关联资源提取关键词。
2. 在任务、文档、测试用例等资源中进行字段匹配。
3. 根据命中字段、关联强度和资源类型计算置信度。
4. 向用户展示命中依据、置信度和来源资源，由用户确认、编辑或忽略。

置信度仅表示规则匹配强弱，不能表述为模型推理概率。当前实现必须保留可解释依据，也不得自动执行高风险业务动作。

| 能力 | 实现位置 | 算法 |
|---|---|---|
| 变更影响分析 | `ChangeRequestImpactAnalyzer` | 关键词提取 → ES 关联查询 → 任务受影响判定 |
| 变更时间线构建 | `ChangeRequestTimelineBuilder` | 事件聚合 + 排序 |
| 搜索 | `SearchBackend` (DB / ES) | ES 全文 + filter |
| 文档关联 | `DocumentRelation` | 用户手动 + 同标签推荐 |

**待补强**（仍在 Track A 内）：
- 影响推荐"用户采纳率"反馈表 → 调权
- 标签相似度（TF-IDF / BM25）替换粗匹配
- 文档段落级（chunk）索引

---

## 四、Track B 落地路线（分四步）

### Step 1：抽象层引入（2-3 天）
- 添加依赖：`spring-ai-starter`（或 `langchain4j-spring-boot-starter`）
- 配置抽象：`AiProvider`（openai / azure / 阿里通义 / 本地 vllm）
- 开关：`ai.llm.enabled=true|false`（默认 false）
- 统一 API：`PromptService.chat(prompt)` / `EmbeddingService.embed(text)`

### Step 2：嵌入向量索引（1-2 周）

推荐使用可替换的 embedding provider 和向量存储适配层。首期先验证数据权限过滤、增量索引、删除同步和成本，再选择 pgvector 或独立向量数据库。
- DB：PostgreSQL `pgvector` 扩展（生产）/ H2 stub（开发）
- 文档分片：500-800 字符 chunk，重叠 100 字符
- 表：`tb_document_chunk(chunk_id, document_id, content, embedding vector(1536), updated_at)`
- 索引：`HNSW` 或 `IVFFlat`
- 写入：文档保存后异步生成 embedding（消息队列）

### Step 3：能力上线（按 ROI 排序）

优先上线检索增强候选召回、变更摘要和可编辑建议草稿。交互式 Copilot 必须等待真实端点、人工确认和审计边界成熟后再启用。任何 LLM 输出都必须经过租户和项目权限过滤。

| 能力 | 触发方式 | 模型选择 | 预期成本 |
|---|---|---|---|
| 文档摘要 | 文档首次保存 | Haiku（便宜） | $0.001/篇 |
| 自然语言搜索 | 搜索框 NL toggle | Sonnet | $0.005/查询 |
| 变更风险打分 | 变更创建后 | Sonnet | $0.01/变更 |
| 测试用例起草 | 用户主动触发 | Sonnet | $0.05/草稿 |
| 任务自动估时 | 任务创建后 | Haiku | $0.002/任务 |

### Step 4：治理与可观测
- **预算控制**：`tb_llm_quota(organization_id, monthly_token_limit, used_tokens)`
- **超额降级**：超过配额自动停用 LLM 路径，回退 Track A
- **缓存**：相同 prompt 24 小时内复用结果（Redis）
- **审计**：所有 LLM 调用入 `tb_llm_call_log`（prompt 摘要 + token 数 + 成本）
- **幻觉防御**：所有 LLM 输出必须带"AI 生成，请核实"标识
- **数据出境**：企业版可选自部署模型（Ollama / vLLM），数据不出网

---

## 五、模型路由策略

```
请求 → 任务类型判定
        │
        ├── 简单（摘要、估时） ─→ Haiku 4.5（成本低）
        ├── 推理（搜索 NL、风险打分） ─→ Sonnet 4.6
        └── 复杂（多步、长文）─→ Opus 4.7
```

参考 `~/.claude/rules/ecc/common/performance.md` 的模型选择策略，与个人工作流一致。

---

## 六、降级矩阵（与 NFR 联动）

| LLM 状态 | 行为 |
|---|---|
| 正常 | 全部 Track B 能力可用 |
| 单 provider 故障 | 自动切换到备用 provider |
| 全部 LLM 不可用 | 隐藏 LLM 入口；提示"AI 暂不可用"；不影响 Track A |
| 超额（quota 用尽）| 仅核心功能可用（如文档摘要），高耗功能降级到 Track A |

---

## 七、对 PRD / 销售口径的影响

| 当前用语 | 建议修订 |
|---|---|
| "智能变更影响分析" | "智能化影响推荐（基于规则 + 可选 LLM 增强）" |
| "AI 自动通知" | "通知规则引擎 + 智能摘要（可选）" |
| "AI 智能拆解任务" | 删除或标注"路线图功能" |

---

## 八、风险登记

| 风险 | 等级 | 缓解 |
|---|---|---|
| LLM 成本失控 | 高 | 配额 + 缓存 + 模型路由 |
| 幻觉导致用户误解 | 高 | 输出标注 + 用户确认 + 反馈通道 |
| 数据出境合规 | 中 | 提供本地模型选项；与租户签 DPA |
| 输出泄露其它租户数据 | 极高 | 检索/Prompt 严格按 organization_id 过滤；不跨租户共享缓存 |
| Provider lockin | 中 | 抽象层 + 多 provider 支持 |

---

## 九、关联文档
- 历史 AI 分卷 → `docs/archive/合并来源/2026-06-18-架构/`
- 产品需求 → `docs/01-需求/PRD-智能项目管理系统.md`
- 可观测性（LLM 调用监控） → `docs/02-架构/可观测性架构.md`
- 安全合规（数据出境） → `docs/02-架构/安全合规设计.md`
