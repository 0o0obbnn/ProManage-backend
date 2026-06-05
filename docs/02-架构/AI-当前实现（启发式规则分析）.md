# ProManage AI 当前实现（启发式规则分析）

## 1. 概述
在当前版本中，ProManage 宣传的“智能变更影响分析”在底层是以 **物理启发式规则引擎（Heuristic Rule Engine）** 的形式实现的，对应核心类为 [ChangeRequestImpactAnalyzer](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/impl/ChangeRequestImpactAnalyzer.java)。

该引擎不依赖于大语言模型（LLM）或向量检索，而是通过匹配变更请求（ChangeRequest）中的**关键词**与项目内其他资源（任务、文档、测试用例）的文本相关性，辅以关联关系链条，计算出可能受波及的影响范围。

---

## 2. 工作机制与算法设计

### 2.1 关键词提取 (Keyword Extraction)
当变更请求被创建或编辑时，分析引擎会提取关键词：
1.  读取 `ChangeRequest.tags`（变更标签）字段。
2.  使用英文/中文逗号（`[,，]`）对标签字段进行拆分，过滤掉空白字符，并转换为全小写。
3.  形成去重后的关键词集合（`Set<String> crKeywords`）。

### 2.2 资源级别置信度评分计算 (Confidence Scoring)

对于项目内的所有资源，引擎会分别计算其受到变更影响的置信度评分（区间为 `[0.0, 1.0]`）。

#### 2.2.1 任务（Task）置信度计算
*   **计算维度**：
    *   如果任务的标签（Labels）与变更关键词存在交集，每匹配一个标签，置信度增加 `0.3`。
    *   如果任务的标题（Title）中包含变更关键词，置信度增加 `0.2`。
    *   如果任务的描述（Description）中包含变更关键词，置信度增加 `0.1`。
    *   如果该任务是当前变更直接关联的任务，置信度直接设为 `1.0`。
*   **信号收集**：命中时将记录具体信号（如 `[Keyword Match: title]`，`[Label Match: xxxx]`）。
*   **阈值过滤**：置信度评分大于 `0.1` 的任务才会被归入影响分析报告。

#### 2.2.2 文档（Document）置信度计算
*   **计算维度**：
    *   如果文档关联的标签与变更关键词存在交集，置信度增加 `0.3`（累加，最高 `0.6`）。
    *   如果文档的标题中包含变更关键词，置信度增加 `0.3`。
    *   如果该文档是变更直接关联文档，置信度设为 `1.0`。
*   **信号收集**：记录匹配到的文档标签或标题命中信号。

#### 2.2.3 测试用例（TestCase）置信度计算
*   **计算维度**：
    *   如果测试用例所属的模块（Module）或用例标题中包含变更关键词，置信度增加 `0.4`。
    *   如果测试用例前置条件或步骤中包含关键词，置信度增加 `0.2`。
*   **信号收集**：记录测试用例标题或前置步骤匹配信号。

---

## 3. 数据呈现与交互
置信度计算完毕后，引擎会将所有受波及的资源（TASK、DOCUMENT、TEST_CASE）按照 `confidence_score` **从高到低进行排序**，生成多条 [ChangeRequestImpact](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/entity/ChangeRequestImpact.java) 实体数据，并写入数据库 `tb_change_request_impact` 中。

前端根据此数据，在变更详情面板的“影响分析”中呈现出置信度进度条以及相应的命中信号（Signals），辅助项目经理进行决策确认。
