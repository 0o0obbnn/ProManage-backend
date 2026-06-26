---
kind: 参考
status: 已废弃
updated: 2026-05-10
---

# ProManage Backend 测试覆盖率分析

**创建日期**: 2026-05-10
**目标**: 量化测试覆盖率并制定补充计划

---

## 📊 当前测试覆盖率状态

### 测试文件统计

**Service 层测试**（14 个文件）：
- DocumentFolderServiceImplTest.java
- DocumentServiceImplTest.java
- DocumentVersionServiceImplTest.java
- NotificationServiceImplTest.java
- OrganizationServiceImplTest.java (30,276 字节 - 最全面)
- PermissionServiceImplTest.java
- ProjectActivityServiceImplTest.java
- ProjectServiceImplTest.java
- SearchServiceImplTest.java
- TagServiceImplTest.java
- TaskServiceImplTest.java
- TaskServiceIntegrationTest.java
- TestCaseServiceImplTest.java
- UserServiceImplTest.java

**API 层测试**（20 个文件）：
- ProjectIntegrationTest.java
- SubscriptionExpiryIntegrationTest.java
- ProjectPermissionIntegrationTest.java
- SoftDeleteFilterIntegrationTest.java
- PerformanceRegressionTest.java
- PaginationIntegrationTest.java
- ControllerIntegrationTest.java
- SearchControllerTest.java
- OrganizationControllerTest.java
- CrossTenantAccess403Test.java
- AuthControllerTest.java
- DocumentControllerTest.java
- RoleBasedPermissionTest.java
- UnauthorizedAccess401Test.java
- WebSocket 相关测试（5 个文件）

**总计**: 34 个测试文件

---

## 🎯 覆盖率目标

| 指标 | 当前状态 | 目标 | 差距 |
|------|---------|------|------|
| 整体行覆盖率 | 未知 | 80% | ? |
| 整体分支覆盖率 | 未知 | 70% | ? |
| 核心模块覆盖率 | 部分模块 100% | 85% | ? |
| 新代码覆盖率 | 未知 | 90% | ? |

---

## 📋 如何运行测试并生成覆盖率报告

### 1. 运行完整测试套件

```bash
# 清理并运行测试
mvn clean test

# 运行测试并生成覆盖率报告
mvn clean test jacoco:report

# 跳过某些测试（如果需要）
mvn test -Dtest='!*Integration*'
```

### 2. 查看覆盖率报告

报告生成位置：
- **HTML 报告**: `target/site/jacoco/index.html`
- **XML 报告**: `target/site/jacoco/jacoco.xml`
- **CSV 报告**: `target/site/jacoco/jacoco.csv`

多模块报告位置：
- `promanage-api/target/site/jacoco/index.html`
- `promanage-service/target/site/jacoco/index.html`
- `promanage-common/target/site/jacoco/index.html`
- `promanage-infrastructure/target/site/jacoco/index.html`
- `promanage-dto/target/site/jacoco/index.html`

### 3. 在浏览器中查看报告

```bash
# macOS
open promanage-api/target/site/jacoco/index.html

# Linux
xdg-open promanage-api/target/site/jacoco/index.html

# Windows
start promanage-api/target/site/jacoco/index.html
```

---

## 🔍 覆盖率分析步骤

### 步骤 1：生成覆盖率报告

```bash
cd /Users/liuyibin/project/promanage-backend
mvn clean test jacoco:report
```

### 步骤 2：分析覆盖率数据

打开 HTML 报告，查看以下信息：

#### 整体覆盖率
- **Instructions**: 指令覆盖率
- **Branches**: 分支覆盖率
- **Cyclomatic Complexity**: 圈复杂度
- **Lines**: 行覆盖率
- **Methods**: 方法覆盖率
- **Classes**: 类覆盖率

#### 模块覆盖率
查看每个模块的覆盖率：
- promanage-common
- promanage-dto
- promanage-infrastructure
- promanage-service
- promanage-api

#### 未覆盖代码
点击红色项查看未覆盖的代码：
- 哪些类未被测试
- 哪些方法未被测试
- 哪些分支未被测试

### 步骤 3：识别关键未覆盖模块

优先级排序：
1. **核心业务逻辑**（高优先级）
   - OrganizationServiceImpl
   - ProjectServiceImpl
   - ChangeRequestServiceImpl
   - UserServiceImpl
   - NotificationServiceImpl

2. **安全相关代码**（高优先级）
   - SecurityConfig
   - JwtTokenProvider
   - PermissionService

3. **基础设施代码**（中优先级）
   - CacheService
   - RedisConfig
   - MyBatisPlusConfig

4. **API 层**（中优先级）
   - Controller 层端点
   - 异常处理

### 步骤 4：制定补充测试计划

#### 测试补充优先级矩阵

| 模块 | 当前覆盖率 | 目标覆盖率 | 优先级 | 预计工作量 |
|------|-----------|-----------|--------|-----------|
| OrganizationServiceImpl | 未知 | 90% | 🔴 P0 | 2 天 |
| ProjectServiceImpl | 未知 | 85% | 🔴 P0 | 2 天 |
| ChangeRequestServiceImpl | 未知 | 85% | 🔴 P0 | 2 天 |
| UserServiceImpl | 未知 | 85% | 🔴 P0 | 1 天 |
| NotificationServiceImpl | 未知 | 80% | 🟠 P1 | 1 天 |
| SecurityConfig | 未知 | 90% | 🔴 P0 | 1 天 |
| JwtTokenProvider | 未知 | 90% | 🔴 P0 | 1 天 |
| PermissionService | 未知 | 85% | 🔴 P0 | 1 天 |
| CacheService | 未知 | 80% | 🟠 P1 | 1 天 |
| Controller 层 | 未知 | 80% | 🟡 P2 | 2 天 |

---

## 📝 测试补充策略

### 1. 单元测试补充

#### 测试框架
- **JUnit 5**: 测试框架
- **Mockito**: Mock 依赖
- **AssertJ**: 断言库
- **MockedStatic**: 模拟静态方法

#### 测试模式

**Service 层测试示例**：
```java
@Test
@DisplayName("创建变更请求 - 成功")
void createChangeRequest_Success() {
    // Given
    ChangeRequest request = new ChangeRequest();
    request.setTitle("Test Change Request");
    request.setProjectId(1L);
    request.setCreatorId(1L);
    request.setStatus(ChangeRequestStatus.DRAFT.getCode());

    when(changeRequestMapper.insert(any(ChangeRequest.class)))
        .thenAnswer(invocation -> {
            ChangeRequest cr = invocation.getArgument(0);
            cr.setId(1L);
            return 1;
        });

    // When
    Long id = changeRequestService.createChangeRequest(request);

    // Then
    assertThat(id).isEqualTo(1L);
    verify(changeRequestMapper, times(1)).insert(any(ChangeRequest.class));
}
```

**异常场景测试**：
```java
@Test
@DisplayName("创建变更请求 - 参数为空")
void createChangeRequest_NullParameter_ThrowException() {
    // Given
    ChangeRequest request = null;

    // When & Then
    assertThatThrownBy(() -> changeRequestService.createChangeRequest(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("变更请求信息不能为空");
}
```

**权限测试**：
```java
@Test
@DisplayName("更新变更请求 - 无权限")
void updateChangeRequest_NoPermission_ThrowException() {
    // Given
    Long currentUserId = 1L;
    Long otherUserId = 2L;
    
    ChangeRequest request = new ChangeRequest();
    request.setId(1L);
    
    mockStatic(SecurityUtils.class);
    when(SecurityUtils.getCurrentUserId()).thenReturn(Optional.of(currentUserId));
    when(permissionService.canAccessChangeRequest(currentUserId, 1L))
        .thenReturn(false);

    // When & Then
    assertThatThrownBy(() -> changeRequestService.updateChangeRequest(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("您无权修改此变更请求");
}
```

### 2. 集成测试补充

#### Testcontainers 配置

```java
@Testcontainers
class ChangeRequestIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
        "postgres:15-alpine"
    )
    .withDatabaseName("promanage_test")
    .withUsername("test")
    .withPassword("test");
    
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
}
```

### 3. 边界条件测试

#### 测试用例清单

**OrganizationServiceImpl**:
- [ ] 创建组织 - 成功
- [ ] 创建组织 - 组织名称已存在
- [ ] 创建组织 - 参数为空
- [ ] 更新组织 - 成功
- [ ] 更新组织 - 组织不存在
- [ ] 更新组织 - 无权限
- [ ] 删除组织 - 成功
- [ ] 删除组织 - 非管理员
- [ ] 删除组织 - 组织不存在
- [ ] 查询组织成员 - 成功
- [ ] 查询组织成员 - 无权限
- [ ] 更新订阅计划 - 成功
- [ ] 更新订阅计划 - 非管理员

**ProjectServiceImpl**:
- [ ] 创建项目 - 成功
- [ ] 创建项目 - 项目名称重复
- [ ] 创建项目 - 组织不存在
- [ ] 更新项目 - 成功
- [ ] 更新项目 - 无权限
- [ ] 删除项目 - 成功
- [ ] 删除项目 - 无权限
- [ ] 查询项目列表 - 分页
- [ ] 查询项目列表 - 搜索
- [ ] 添加项目成员 - 成功
- [ ] 添加项目成员 - 成员已存在
- [ ] 移除项目成员 - 成功

**ChangeRequestServiceImpl**:
- [ ] 创建变更请求 - 成功
- [ ] 创建变更请求 - 项目不存在
- [ ] 创建变更请求 - 参数为空
- [ ] 更新变更请求 - 成功
- [ ] 更新变更请求 - 状态不允许
- [ ] 更新变更请求 - 无权限
- [ ] 删除变更请求 - 成功
- [ ] 删除变更请求 - 无权限
- [ ] 查询变更请求 - 分页
- [ ] 查询变更请求 - 按状态过滤
- [ ] 审批变更请求 - 成功
- [ ] 审批变更请求 - 无权限
- [ ] 批量更新状态 - 成功
- [ ] 批量更新状态 - 部分失败

**UserServiceImpl**:
- [ ] 创建用户 - 成功
- [ ] 创建用户 - 用户名已存在
- [ ] 创建用户 - 邮箱已存在
- [ ] 更新用户 - 成功
- [ ] 更新用户 - 无权限
- [ ] 更新密码 - 成功
- [ ] 更新密码 - 旧密码错误
- [ ] 重置密码 - 成功
- [ ] 重置密码 - 非管理员
- [ ] 删除用户 - 成功
- [ ] 删除用户 - 非管理员
- [ ] 查询用户列表 - 分页
- [ ] 查询用户列表 - 搜索

**NotificationServiceImpl**:
- [ ] 发送通知 - 成功
- [ ] 发送通知 - 用户不存在
- [ ] 查询通知 - 分页
- [ ] 查询通知 - 无权限
- [ ] 标记已读 - 成功
- [ ] 标记已读 - 通知不存在
- [ ] 批量标记已读 - 成功
- [ ] 删除通知 - 成功
- [ ] 批量删除 - 成功
- [ ] 获取未读数量 - 成功
- [ ] 获取未读数量 - 无权限

---

## 🎯 测试补充实施计划

### 第 1-2 天：补充核心业务逻辑测试

**目标模块**:
- OrganizationServiceImpl
- ProjectServiceImpl
- ChangeRequestServiceImpl

**预期成果**:
- 每个模块覆盖率提升 15-20%
- 覆盖主要业务流程
- 覆盖异常场景

### 第 3-4 天：补充安全和权限测试

**目标模块**:
- UserServiceImpl
- NotificationServiceImpl
- SecurityConfig
- JwtTokenProvider

**预期成果**:
- 安全相关代码覆盖率 ≥ 90%
- 权限检查逻辑全覆盖

### 第 5 天：测试覆盖率验证和报告

**任务**:
- 运行完整测试套件
- 生成覆盖率报告
- 验证是否达到目标
- 制定进一步优化计划

---

## 📊 覆盖率检查点

### 每日检查
- [ ] 新增测试用例通过
- [ ] 覆盖率有所提升
- [ ] 无测试回退

### 每周检查
- [ ] 整体覆盖率 ≥ 目标值
- [ ] 核心模块覆盖率 ≥ 85%
- [ ] 无阻塞性问题

---

## 🔧 工具配置

### JaCoCo 配置

已在 `pom.xml` 中配置：
```xml
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.12</version>
    <executions>
        <execution>
            <id>prepare-agent</id>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
        </execution>
        <execution>
            <id>check</id>
            <goals>
                <goal>check</goal>
            </goals>
            <configuration>
                <rules>
                    <rule>
                        <element>PACKAGE</element>
                        <limits>
                            <limit>
                                <counter>LINE</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.70</minimum>
                            </limit>
                            <limit>
                                <counter>BRANCH</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.60</minimum>
                            </limit>
                        </limits>
                    </rule>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

### SonarQube 集成

覆盖率报告将自动上传到 SonarQube：
```xml
<sonar.coverage.jacoco.xmlReportPaths>
    promanage-common/target/site/jacoco/jacoco.xml,
    promanage-dto/target/site/jacoco/jacoco.xml,
    promanage-infrastructure/target/site/jacoco/jacoco.xml,
    promanage-service/target/site/jacoco/jacoco.xml,
    promanage-api/target/site/jacoco/jacoco.xml
</sonar.coverage.jacoco.xmlReportPaths>
```

---

## 📈 预期成果

### 第 2 周结束时

| 指标 | 目标 | 状态 |
|------|------|------|
| 整体行覆盖率 | ≥ 70% | ⏳ 待验证 |
| 整体分支覆盖率 | ≥ 60% | ⏳ 待验证 |
| 核心模块覆盖率 | ≥ 85% | ⏳ 待验证 |
| 新增测试用例 | 50+ | ⏳ 待完成 |
| 测试覆盖率报告 | 生成 | ⏳ 待完成 |

---

## 🚀 下一步行动

1. **立即执行**：
   ```bash
   mvn clean test jacoco:report
   ```

2. **查看报告**：
   ```bash
   open promanage-service/target/site/jacoco/index.html
   ```

3. **分析未覆盖代码**：
   - 识别覆盖率和未覆盖的类/方法
   - 确定补充测试优先级

4. **开始补充测试**：
   - 按照优先级矩阵编写测试用例
   - 确保每个测试用例有清晰的文档

---

**文档创建人**: Sisyphus
**最后更新**: 2026-05-10
