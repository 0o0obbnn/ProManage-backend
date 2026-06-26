---
kind: 参考
status: 已废弃
updated: 2026-06-18
role: history
authority: backend
superseded_by: ../../../02-架构/AI能力实现路径.md
---

# ProManage AI 下阶段 LLM 引入方案（路线图）

> 本文有效结论已于 2026-06-18 合并到 `02-架构/AI能力实现路径.md`，仅作为合并来源保留。

## 1. 演进愿景
当前版本的变更影响分析完全基于分词与关键词字面量匹配，无法理解深层的语义关联（例如：变更标签为“登录”，但文档中写的是“身份验证”，字面量匹配将无法识别此关联）。

下阶段我们将引入**大语言模型（LLM）与检索增强生成（RAG）**技术，将现有的启发式匹配引擎升级为智能语义理解引擎，提供项目级智能问答与深度影响评估。

---

## 2. 技术选型与整体架构

### 2.1 核心选型
*   **LLM 开发框架**：[LangChain4j](https://github.com/langchain4j/langchain4j) —— 目前 Java 生态中最活跃、最契合 Spring Boot 3.x 的大模型集成框架。
*   **向量数据库**：**PGVector** —— 充分利用项目已有的 PostgreSQL 生产数据库，通过安装插件 `pgvector` 扩展向量存取能力，免去引入独立向量库（如 Milvus/Chroma）的运维开销。
*   **本地模型支持**：支持通过 **Ollama** 本地私有化部署 Llama3 / Qwen 等开源模型，确保企业用户数据不出内网。

### 2.2 逻辑架构设计
```
┌──────────────────────────────────────────────────────────────┐
│                    Document & Resource                       │
└──────────────────────────────┬───────────────────────────────┘
                               ↓
                       Text Segmenter (Chunking)
                               ↓
                   Embedding Model (e.g., bge-large-zh)
                               ↓
┌──────────────────────────────────────────────────────────────┐
│                  PostgreSQL / PGVector                       │
└──────────────────────────────┬───────────────────────────────┘
                               ↓
           Semantic Similarity Search (Cosine Distance)
                               ↓
             Prompt Assembler (Context + CR tags)
                               ↓
┌──────────────────────────────────────────────────────────────┐
│                     LLM (Ollama / OpenAI)                    │
└──────────────────────────────┬───────────────────────────────┘
                               ↓
            Structured Impact Analysis Summary Report
```

---

## 3. 具体实施步骤

### 阶段一：向量化与知识库构建
1.  **分片处理**：引入 `langchain4j-core` 的 `DocumentSplitter`，对项目文档（PRD、API 设计、部署说明）进行分片（每个 Chunk 大小约 500 字符，重叠度 50 字符）。
2.  **向量生成与存储**：使用开源的 Embedding 模型（如 `BAAI/bge-small-zh-v1.5`）将分片文本转化为 512 维向量，写入由 Mybatis-Plus 扩展支持的 `tb_document_vector` 表中。

### 阶段二：检索增强变更分析 (RAG Integration)
1.  **语义检索**：当用户创建变更请求时，提取变更的“标题+描述”，利用 Embedding 模型转化为查询向量，通过 SQL `ORDER BY vector <=> query_vector LIMIT 5` 从 PGVector 召回最相关的文档分片。
2.  **Prompt 构建**：将召回的文档分片上下文连同变更请求的属性拼接成 Prompt。
3.  **模型推理**：调用本地或云端 LLM，要求其输出非格式化的推理结论（如：“本次关于支付密码的修改，直接波及了《API设计说明书》中关于密码传输加密的章节，并可能导致《支付流程测试用例》中的第 4 步失效”）。
4.  **结果保存**：将生成的深度报告写入 `tb_change_request_impact.ai_summary` 字段，作为辅助决策呈现。

### 阶段三：交互式 AI 助理（Copilot Panel）
1.  在前端 Chassis 侧边栏开启 AI 协作面板。
2.  后端基于 `langchain4j-websocket` 建立会话，支持用户直接就项目文档、任务状态进行自然语言问答，实现无缝的项目知识库检索。
