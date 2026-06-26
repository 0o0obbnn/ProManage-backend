---
kind: 参考
status: 已废弃
updated: 2026-05-26
---

# ProManage AI-Agent 架构文档

## AI功能概览

ProManage 中的AI能力主要用于智能化辅助，提升团队协作效率。

---

## 1. 变更影响分析Agent

### 功能描述

当用户创建或修改变更请求时，AI自动分析受影响的文档、任务和其他资源。

### 处理流程

```
用户提交变更请求
        ↓
触发变更分析Agent
        ↓
解析变更内容（标题、描述、关联资源）
        ↓
┌─────────────────────────────────────┐
│        影响分析引擎                   │
├─────────────────────────────────────┤
│  1. 关键词提取                        │
│  2. 关联文档搜索（Elasticsearch）     │
│  3. 关联任务分析                      │
│  4. 成员影响评估                      │
└─────────────────────────────────────┘
        ↓
生成影响分析报告
        ↓
自动通知相关方
```

### 技术实现

```java
public class ChangeImpactAnalysisAgent {
    
    public ChangeAnalysisResult analyze(ChangeRequest changeRequest) {
        // 1. 提取关键词
        List<String> keywords = extractKeywords(changeRequest.getDescription());
        
        // 2. 搜索相关文档
        List<Document> relatedDocs = searchRelatedDocuments(keywords, changeRequest.getProjectId());
        
        // 3. 分析关联任务
        List<Task> relatedTasks = analyzeRelatedTasks(relatedDocs);
        
        // 4. 评估成员影响
        List<User> affectedMembers = evaluateAffectedMembers(relatedDocs, relatedTasks);
        
        return ChangeAnalysisResult.builder()
            .relatedDocuments(relatedDocs)
            .relatedTasks(relatedTasks)
            .affectedMembers(affectedMembers)
            .impactScore(calculateImpactScore(relatedDocs, relatedTasks))
            .build();
    }
}
```

### 配置参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| maxRelatedDocuments | 10 | 最大关联文档数 |
| maxRelatedTasks | 20 | 最大关联任务数 |
| similarityThreshold | 0.6 | 相似度阈值 |

---

## 2. 智能搜索推荐Agent

### 功能描述

根据用户输入和上下文，智能推荐搜索结果和相关内容。

### 技术实现

```java
public class SearchRecommendationAgent {
    
    public SearchRecommendation recommend(String query, UserContext context) {
        // 1. 意图识别
        SearchIntent intent = recognizeIntent(query);
        
        // 2. 上下文增强
        String enhancedQuery = enhanceWithContext(query, context);
        
        // 3. 历史学习
        List<String> personalizedTerms = learnFromHistory(context.getUserId());
        
        // 4. 生成推荐
        return SearchRecommendation.builder()
            .primaryResults(elasticsearch.search(enhancedQuery))
            .suggestedFilters(generateSuggestedFilters(intent))
            .relatedSearches(generateRelatedSearches(query))
            .personalizedTerms(personalizedTerms)
            .build();
    }
}
```

### 搜索意图分类

| 意图 | 描述 | 搜索策略 |
|------|------|----------|
| DOCUMENT | 查找文档 | 全文搜索+高亮 |
| TASK | 查找任务 | 任务状态+负责人 |
| PROJECT | 查找项目 | 项目信息聚合 |
| CHANGE | 查找变更 | 变更状态+审批人 |
| USER | 查找用户 | 用户信息+活跃度 |

---

## 3. 通知优化Agent

### 功能描述

根据用户行为和偏好，智能优化通知内容和发送时机。

### 处理流程

```
事件触发
        ↓
通知规则匹配
        ↓
┌─────────────────────────────────────┐
│        通知优化引擎                   │
├─────────────────────────────────────┤
│  1. 用户偏好分析                      │
│  2. 通知内容摘要                      │
│  3. 批量通知合并                      │
│  4. 最佳发送时机                      │
└─────────────────────────────────────┘
        ↓
发送优化后的通知
```

### 通知合并策略

| 场景 | 合并方式 | 合并时间窗口 |
|------|----------|--------------|
| 同一文档多次编辑 | 合并为一条摘要 | 1小时内 |
| 多个任务状态变更 | 合并为项目动态 | 2小时内 |
| 多条评论通知 | 按讨论线程合并 | 4小时内 |

---

## 4. 文档摘要生成

### 功能描述

自动生成文档摘要，便于快速了解文档内容。

### 技术实现

```java
public class DocumentSummaryAgent {
    
    public String generateSummary(Document document) {
        // 1. 提取关键段落
        List<Paragraph> keyParagraphs = extractKeyParagraphs(document.getContent());
        
        // 2. 提取关键句子
        List<String> keySentences = extractKeySentences(keyParagraphs);
        
        // 3. 生成摘要
        String summary = summarize(keySentences);
        
        return summary;
    }
}
```

### 配置参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| summaryLength | 200 | 摘要长度（字符） |
| keyParagraphCount | 5 | 关键段落数量 |
| extractMethod | textrank | 提取算法 |

---

## 5. 智能推荐服务

### 功能描述

基于用户行为和历史数据，智能推荐可能感兴趣的内容。

### 推荐算法

```
┌─────────────────────────────────────────────────────────┐
│                    推荐引擎                              │
├─────────────────────────────────────────────────────────┤
│                                                          │
│  基于内容的推荐                                           │
│  └─ 分析文档特征，推荐相似内容                           │
│                                                          │
│  协同过滤推荐                                            │
│  └─ 分析相似用户行为，推荐热门内容                       │
│                                                          │
│  时序推荐                                                │
│  └─ 基于时间序列，推荐最近更新的关注内容                 │
│                                                          │
└─────────────────────────────────────────────────────────┘
```

### 冷启动策略

| 场景 | 策略 |
|------|------|
| 新用户 | 基于项目热门内容推荐 |
| 新文档 | 基于标签匹配推荐给相关用户 |
| 新项目 | 推荐类似项目参考 |

---

## AI服务配置

### 依赖服务

| 服务 | 用途 | 可选 |
|------|------|------|
| OpenAI API | 摘要生成、意图识别 | 是 |
| Elasticsearch | 文档搜索 | 是 |
| Redis | 缓存 | 是 |

### 配置示例

```yaml
ai:
  enabled: true
  openai:
    api-key: ${OPENAI_API_KEY:sk-xxx}
    model: gpt-3.5-turbo
    timeout: 30s
  search:
    similarity-threshold: 0.6
    max-results: 20
  notification:
    batch-window: 1h
    max-batch-size: 10
```

---
最后更新: 2024-12-30
