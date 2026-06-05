---
kind: 参考
status: 当前
updated: 2026-05-10
---

# ProManage Backend 性能测试计划

## 测试概述

**测试工具**: Apache JMeter 5.6+
**测试环境**: Staging / Production-like
**测试日期**: 2026-05-10

## 测试场景

### 1. 用户认证流程

**测试目标**: 验证登录和注册接口的性能
**并发用户**: 50, 100, 200
**Ramp-up 时间**: 30秒
**持续时间**: 5分钟

**测试步骤**:
1. POST /api/auth/login - 用户登录
2. POST /api/auth/register - 用户注册
3. GET /api/auth/me - 获取当前用户信息

**性能指标**:
- 目标 QPS: 100+
- 目标 P95 响应时间: < 200ms
- 目标 P99 响应时间: < 500ms
- 目标错误率: < 1%

---

### 2. 项目管理接口

**测试目标**: 验证项目 CRUD 操作的性能
**并发用户**: 30, 60, 100
**Ramp-up 时间**: 20秒
**持续时间**: 10分钟

**测试步骤**:
1. GET /api/projects - 查询项目列表（分页）
2. POST /api/projects - 创建项目
3. GET /api/projects/{id} - 查询项目详情
4. PUT /api/projects/{id} - 更新项目
5. DELETE /api/projects/{id} - 删除项目

**性能指标**:
- 目标 QPS: 50+
- 目标 P95 响应时间: < 300ms
- 目标 P99 响应时间: < 800ms
- 目标错误率: < 0.5%

---

### 3. 文档管理接口

**测试目标**: 验证文档上传和查询的性能
**并发用户**: 20, 40, 80
**Ramp-up 时间**: 15秒
**持续时间**: 5分钟

**测试步骤**:
1. GET /api/documents - 查询文档列表
2. POST /api/documents/upload - 上传文档
3. GET /api/documents/{id} - 下载文档
4. GET /api/documents/{id}/versions - 查询文档版本

**性能指标**:
- 目标 QPS: 30+
- 目标 P95 响应时间: < 500ms（上传）, < 200ms（查询）
- 目标 P99 响应时间: < 2s（上传）, < 500ms（查询）
- 目标错误率: < 1%

---

### 4. 搜索接口

**测试目标**: 验证全文搜索的性能
**并发用户**: 10, 20, 40
**Ramp-up 时间**: 10秒
**持续时间**: 5分钟

**测试步骤**:
1. GET /api/search?q=keyword - 搜索项目
2. GET /api/search?q=keyword&type=document - 搜索文档
3. GET /api/search?q=keyword&type=user - 搜索用户

**性能指标**:
- 目标 QPS: 20+
- 目标 P95 响应时间: < 400ms
- 目标 P99 响应时间: < 1s
- 目标错误率: < 2%

---

### 5. 变更管理接口

**测试目标**: 验证变更请求管理的性能
**并发用户**: 20, 40, 60
**Ramp-up 时间**: 15秒
**持续时间**: 10分钟

**测试步骤**:
1. GET /api/change-requests - 查询变更请求列表
2. POST /api/change-requests - 创建变更请求
3. PUT /api/change-requests/{id}/approve - 审批变更请求
4. GET /api/change-requests/{id} - 查询变更请求详情

**性能指标**:
- 目标 QPS: 40+
- 目标 P95 响应时间: < 300ms
- 目标 P99 响应时间: < 600ms
- 目标错误率: < 1%

---

## 测试数据准备

### 基础数据
- 测试用户: 100 个
- 测试组织: 10 个
- 测试项目: 50 个
- 测试文档: 200 个
- 测试变更请求: 100 个

### 测试文件
- 文档文件: 1KB, 10KB, 100KB, 1MB 各若干
- 上传路径: `/tmp/performance-test-files/`

---

## JMeter 测试计划配置

### 基本配置

```xml
<?xml version="1.0" encoding="UTF-8"?>
<jmeterTestPlan version="1.2" properties="5.0">
  <hashTree>
    <TestPlan guiclass="TestPlanGui" testclass="TestPlan" testname="ProManage Performance Test">
      <elementProp name="TestPlan.user_defined_variables" elementType="Arguments">
        <collectionProp name="Arguments.arguments">
          <elementProp name="BASE_URL" elementType="Argument">
            <stringProp name="Argument.name">BASE_URL</stringProp>
            <stringProp name="Argument.value">http://localhost:8080/api</stringProp>
            <stringProp name="Argument.metadata">=</stringProp>
          </elementProp>
          <elementProp name="AUTH_TOKEN" elementType="Argument">
            <stringProp name="Argument.name">AUTH_TOKEN</stringProp>
            <stringProp name="Argument.value">${__P(login_result,token,)}</stringProp>
            <stringProp name="Argument.metadata">=</stringProp>
          </elementProp>
        </collectionProp>
      </elementProp>
      <elementProp name="TestPlan.user_define_classpath" elementType="Arguments">
        <collectionProp name="Arguments.arguments"/>
      </elementProp>
    </TestPlan>
  </hashTree>
</jmeterTestPlan>
```

### 线程组配置

#### 场景 1: 用户认证流程

```xml
<ThreadGroup guiclass="ThreadGroupGui" testclass="ThreadGroup" testname="Auth Flow">
  <stringProp name="ThreadGroup.num_threads">100</stringProp>
  <stringProp name="ThreadGroup.ramp_time">30</stringProp>
  <stringProp name="ThreadGroup.duration">300</stringProp>
  <boolProp name="ThreadGroup.scheduler">true</boolProp>
  <stringProp name="ThreadGroup.scheduler">UniformRandomTimer</stringProp>
  <elementProp name="ThreadGroup.main_controller" elementType="LoopController">
    <boolProp name="LoopController.continue_forever">false</boolProp>
    <stringProp name="LoopController.loops">5</stringProp>
  </elementProp>
</ThreadGroup>
```

#### 场景 2: 项目管理接口

```xml
<ThreadGroup guiclass="ThreadGroupGui" testclass="ThreadGroup" testname="Project Management">
  <stringProp name="ThreadGroup.num_threads">60</stringProp>
  <stringProp name="ThreadGroup.ramp_time">20</stringProp>
  <stringProp name="ThreadGroup.duration">600</stringProp>
  <boolProp name="ThreadGroup.scheduler">true</boolProp>
  <stringProp name="ThreadGroup.scheduler">UniformRandomTimer</stringProp>
</ThreadGroup>
```

---

## HTTP 请求配置

### 登录请求

```xml
<HTTPSamplerProxy guiclass="HTTPSamplerProxy" testclass="HTTPSamplerProxy" testname="Login">
  <boolProp name="HTTPSampler.useKeepAlive">true</boolProp>
  <stringProp name="HTTPSampler.domain">${BASE_URL}</stringProp>
  <stringProp name="HTTPSampler.port"></stringProp>
  <stringProp name="HTTPSampler.protocol">http</stringProp>
  <stringProp name="HTTPSampler.contentEncoding">UTF-8</stringProp>
  <stringProp name="HTTPSampler.path">/auth/login</stringProp>
  <stringProp name="HTTPSampler.method">POST</stringProp>
  <boolProp name="HTTPSampler.follow_redirects">true</boolProp>
  <boolProp name="HTTPSampler.auto_redirects">false</boolProp>
  <boolProp name="HTTPSampler.useCache">true</boolProp>
  <boolProp name="HTTPSampler.DO_MULTIPART_POST">true</boolProp>
  <elementProp name="HTTPsampler.Arguments" elementType="Arguments">
    <collectionProp name="Arguments.arguments">
      <elementProp name="username" elementType="HTTPArgument">
        <stringProp name="Argument.name">username</stringProp>
        <stringProp name="Argument.value">testuser_${__threadNum}</stringProp>
        <stringProp name="Argument.metadata">=</stringProp>
        <boolProp name="HTTPArgument.always_encode">false</boolProp>
      </elementProp>
      <elementProp name="password" elementType="HTTPArgument">
        <stringProp name="Argument.name">password</stringProp>
        <stringProp name="Argument.value">Test@123456</stringProp>
        <stringProp name="Argument.metadata">=</stringProp>
        <boolProp name="HTTPArgument.always_encode">false</boolProp>
      </elementProp>
    </collectionProp>
  </elementProp>
</HTTPSamplerProxy>
```

---

## 断言配置

### 响应时间断言

```xml
<DurationAssertion guiclass="DurationAssertionGui" testclass="DurationAssertion" testname="Response Time < 500ms">
  <stringProp name="DurationAssertion.duration">500</stringProp>
</DurationAssertion>
```

### 响应码断言

```xml
<ResponseCodeAssertion guiclass="ResponseCodeAssertionGui" testclass="ResponseCodeAssertion" testname="Response Code = 200">
  <collectionProp name="ResponseCodeAssertion.test_codes">
    <stringProp name="200">200</stringProp>
  </collectionProp>
</ResponseCodeAssertion>
```

---

## 监听器配置

### 汇总报告

```xml
<ResultCollector guiclass="SummaryReport" testname="Summary Report"/>
```

### 聚合报告

```xml
<ResultCollector guiclass="StatVisualizer" testname="Aggregate Report"/>
```

### 响应时间图

```xml
<ResultCollector guiclass="ResponseTimeVisualizer" testname="Response Times"/>
```

### 查看结果树

```xml
<ResultCollector guiclass="ViewResultsFullVisualizer" testname="View Results Tree"/>
```

---

## 测试执行步骤

### 1. 准备测试环境

```bash
# 启动应用
cd /Users/liuyibin/project/promanage-backend
mvn spring-boot:run -Dspring.profiles.active=test
```

### 2. 准备测试数据

```bash
# 运行数据准备脚本
cd scripts/performance
./prepare-test-data.sh
```

### 3. 执行性能测试

```bash
# 使用 GUI 模式
jmeter -t performance-test-plan.jmx

# 使用命令行模式（推荐）
jmeter -n -t performance-test-plan.jmx -l results.jtl -e -o report/

# 生成 HTML 报告
jmeter -g results.jtl -o html-report/
```

### 4. 分析测试结果

打开 `html-report/index.html` 查看详细报告。

---

## 性能基线目标

| 指标 | 目标值 | 当前值 | 状态 |
|------|--------|--------|------|
| 登录 QPS (50 用户) | 100+ | ? | ⏳ 待测试 |
| 登录 P95 响应时间 | < 200ms | ? | ⏳ 待测试 |
| 项目列表 QPS (60 用户) | 50+ | ? | ⏳ 待测试 |
| 项目列表 P95 响应时间 | < 300ms | ? | ⏳ 待测试 |
| 文档上传 QPS (40 用户) | 30+ | ? | ⏳ 待测试 |
| 文档上传 P95 响应时间 | < 500ms | ? | ⏳ 待测试 |
| 搜索 QPS (20 用户) | 20+ | ? | ⏳ 待测试 |
| 搜索 P95 响应时间 | < 400ms | ? | ⏳ 待测试 |

---

## 性能瓶颈识别

### 监控指标

在测试过程中监控以下指标：

1. **应用指标**
   - JVM 内存使用
   - GC 频率和暂停时间
   - 线程数
   - CPU 使用率

2. **数据库指标**
   - 连接池使用率
   - 慢查询日志
   - 锁等待时间
   - 索引使用情况

3. **缓存指标**
   - 缓存命中率
   - 缓存大小
   - 缓存过期频率

### 常见瓶颈

1. **数据库连接池不足**
   - 症状：连接池满，请求等待
   - 解决：增加连接池大小，优化查询

2. **N+1 查询问题**
   - 症状：响应时间随数据量增长
   - 解决：使用 JOIN 或批量查询

3. **缓存未命中**
   - 症状：缓存命中率低
   - 解决：调整缓存策略，增加缓存点

4. **GC 频繁**
   - 病状：GC 暂停时间长
   - 解决：增加堆内存，优化对象创建

---

## 测试报告模板

### 执行摘要

- **测试日期**: YYYY-MM-DD
- **测试环境**: Staging
- **测试场景**: 5 个
- **总请求数**: XXX
- **平均响应时间**: XXX ms
- **错误率**: X.X%
- **总体评价**: 通过/失败

### 详细结果

| 场景 | 并发用户 | 总请求数 | 平均响应时间 | P95 | P99 | 错误率 | 状态 |
|------|---------|---------|-------------|-----|-----|--------|------|
| 用户认证 | 100 | XXXX | XXX ms | XXX ms | XXX ms | X.X% | ? |
| 项目管理 | 60 | XXXX | XXX ms | XXX ms | XXX ms | X.X% | ? |
| 文档管理 | 40 | XXXX | XXX ms | XXX ms | XXX ms | X.X% | ? |
| 搜索 | 20 | XXXX | XXX ms | XXX ms | XXX ms | X.X% | ? |
| 变更管理 | 60 | XXXX | XXX ms | XXX ms | XXX ms | X.X% | ? |

### 瓶颈分析

[识别出的性能瓶颈列表]

### 优化建议

[针对瓶颈的优化建议]

---

**测试计划创建人**: Sisyphus
**最后更新**: 2026-05-10
