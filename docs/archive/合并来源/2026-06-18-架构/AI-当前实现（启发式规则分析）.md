---
kind: 参考
status: 已废弃
updated: 2026-06-18
role: history
authority: backend
superseded_by: ../../../02-架构/AI能力实现路径.md
---

# ProManage AI 当前实现（启发式规则分析）

> 本文有效结论已于 2026-06-18 合并到 `02-架构/AI能力实现路径.md`，仅作为合并来源保留。

## 1. 概述
在当前版本中，ProManage 宣传的“智能变更影响分析”在底层是以 **物理启发式规则引擎（Heuristic Rule Engine）** 的形式实现的，对应核心类为 [ChangeRequestImpactAnalyzer](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/impl/ChangeRequestImpactAnalyzer.java)。

该引擎不依赖于大语言模型（LLM）或向量检索，而是通过匹配变更请求（ChangeRequest）中的**关键词**与项目内其他资源（任务、文档、测试用例）的文本相关性，辅以关联关系链条，计算出可能受波及的影响范围。

---

## 2. 工作机制与算法设计

### 2.1 关键词提取 (Keyword Extraction)
当变更请求被创建或编辑时，分析引擎会提取关键词：
1.  读取 `ChangeRequest.tags`（变更标签）字段。
2.  使用英文/中文逗号（`[,，]`）对标签字段进行拆分，过滤掉空白字符，并转换为全小写。
3.  从 `ChangeRequest.title` 与 `ChangeRequest.description` 中按空白/标点切词，并过滤常见英文停用词。
4.  形成去重后的关键词集合（`Set<String> crKeywords`）。

### 2.2 资源级别置信度评分计算 (Confidence Scoring)

对于项目内的所有资源，引擎会分别计算其受到变更影响的置信度评分（区间为 `[0.0, 1.0]`）。

评分从 `0.0` 起步；仅与变更请求存在明确命中信号的资源会加分。单纯属于同一项目、同一列表或同一批查询结果，不再作为受影响信号。置信度评分大于 `0.1` 的资源才会被归入影响分析报告。

#### 2.2.1 任务（Task）置信度计算
*   **计算维度**：
    *   如果任务标题或标签与变更关键词存在交集，记录 `keyword_overlap:*`，并按重合比例加权。
    *   如果任务负责人等于变更请求发起人，记录 `shared_assignee:*`。
    *   如果任务存在依赖链信号，记录 `has_dependents:count=*`，并按数量加权。
    *   如果变更标题与任务标题有明显重合，记录 `title_overlap:*`。
*   **信号收集**：命中时将记录具体信号（如 `keyword_overlap:authentication`、`shared_assignee:100`）。

#### 2.2.2 文档（Document）置信度计算
*   **计算维度**：
    *   如果文档标题或摘要与变更关键词存在交集，记录 `keyword_overlap:*`，并按重合比例加权。
    *   如果文档存在标签关联，记录 `has_document_tags:count=*` 作为解释信号；标签存在本身不单独构成影响命中。
*   **信号收集**：记录文档标题、摘要或标签解释信号。单纯同项目不再记录为命中信号。

#### 2.2.3 测试用例（TestCase）置信度计算
*   **计算维度**：
    *   如果测试用例绑定需求，记录 `linked_requirement:*`。
    *   如果测试用例绑定的任务属于同一项目，记录 `linked_task_in_project:*`。
    *   如果测试用例标题或标签与变更关键词存在交集，记录 `keyword_overlap:*`，并按重合比例加权。
*   **信号收集**：记录测试用例需求、任务链路或关键词命中信号。

---

## 3. 数据呈现与交互
置信度计算完毕后，引擎会将所有受波及的资源（TASK、DOCUMENT、TEST_CASE）按照 `confidence_score` **从高到低进行排序**，生成多条 [ChangeRequestImpact](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/entity/ChangeRequestImpact.java) 实体数据，并写入数据库 `tb_change_request_impact` 中。

前端根据此数据，在变更详情面板的“影响分析”中呈现出置信度进度条以及相应的命中信号（Signals），辅助项目经理进行决策确认。
