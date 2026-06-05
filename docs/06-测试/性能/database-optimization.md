---
kind: 参考
status: 当前
updated: 2026-05-10
---

# ProManage Backend 数据库查询优化建议

**创建日期**: 2026-05-10
**目标**: 优化数据库查询性能，提升系统响应速度

---

## 🔍 当前查询分析

### 可能的查询问题

基于项目结构和常见模式，以下查询可能存在性能问题：

1. **N+1 查询问题**
   - 位置：Project、Document、ChangeRequest 等关联查询
   - 影响：随数据量增长，响应时间线性增长
   - 优先级：🔴 高

2. **缺少索引**
   - 位置：WHERE、JOIN、ORDER BY 字段
   - 影响：全表扫描
   - 优先级：🔴 高

3. **大结果集分页**
   - 位置：列表查询
   - 影响：内存占用高，响应时间长
   - 优先级：🟠 中

4. **SELECT * 查询**
   - 位置：所有 Mapper
   - 影响：不必要的数据传输
   - 优先级：🟡 低

---

## 📊 优化建议

### 1. 添加缺失索引

#### 项目表索引

```sql
-- 项目表索引
CREATE INDEX idx_project_org_id ON projects(organization_id);
CREATE INDEX idx_project_creator_id ON projects(creator_id);
CREATE INDEX idx_project_status ON projects(status);
CREATE INDEX idx_project_name_trgm ON projects USING gin(name gin_trgm_ops);
CREATE INDEX idx_project_created_at ON projects(created_at);

-- 项目成员表索引
CREATE INDEX idx_project_member_project_id ON project_members(project_id);
CREATE INDEX idx_project_member_user_id ON project_members(user_id);
CREATE INDEX idx_project_member_role ON project_members(role);
CREATE UNIQUE INDEX idx_project_member_unique ON project_members(project_id, user_id);
```

#### 文档表索引

```sql
-- 文档表索引
CREATE INDEX idx_document_project_id ON documents(project_id);
CREATE INDEX idx_document_folder_id ON documents(folder_id);
CREATE INDEX idx_document_created_by ON documents(created_by);
CREATE INDEX idx_document_status ON documents(status);
CREATE INDEX idx_document_title_trgm ON documents USING gin(title gin_trgm_ops);
CREATE INDEX idx_document_content_trgm ON documents USING gin(content gin_trgm_ops);
```

#### 变更请求表索引

```sql
-- 变更请求表索引
CREATE INDEX idx_change_request_project_id ON change_requests(project_id);
CREATE INDEX idx_change_request_creator_id ON change_requests(creator_id);
CREATE INDEX idx_change_request_status ON change_requests(status);
CREATE INDEX idx_change_request_type ON change_requests(type);
CREATE INDEX idx_change_request_created_at ON change_requests(created_at);
```

#### 用户表索引

```sql
-- 用户表索引
CREATE INDEX idx_user_username ON users(username);
CREATE INDEX idx_user_email ON users(email);
CREATE INDEX idx_user_status ON users(status);
CREATE INDEX idx_user_org_id ON users(organization_id);
CREATE UNIQUE INDEX idx_user_username_unique ON users(username);
CREATE UNIQUE INDEX idx_user_email_unique ON users(email);
```

#### 通知表索引

```sql
-- 通知表索引
CREATE INDEX idx_notification_user_id ON notifications(user_id);
CREATE INDEX idx_notification_is_read ON notifications(is_read);
CREATE INDEX idx_notification_created_at ON notifications(created_at);
```

---

### 2. 优化 N+1 查询

#### 问题示例

```java
// 不好的做法 - N+1 查询
List<Project> projects = projectMapper.selectList(null);
for (Project project : projects) {
    // 每个项目都会执行一次查询
    List<ProjectMember> members = projectMemberMapper.selectList(
        new LambdaQueryWrapper<ProjectMember>()
            .eq(ProjectMember::getProjectId, project.getId())
    );
    project.setMembers(members);
}
```

#### 优化方案 1：使用 JOIN

```java
// 优化方案 - 使用 JOIN
@Select("SELECT p.*, pm.* FROM projects p " +
         "LEFT JOIN project_members pm ON p.id = pm.project_id " +
         "WHERE p.organization_id = #{orgId}")
List<Project> getProjectsWithMembers(@Param("orgId") Long orgId);
```

#### 优化方案 2：批量查询

```java
// 优化方案 - 批量查询
List<Project> projects = projectMapper.selectList(null);
List<Long> projectIds = projects.stream()
    .map(Project::getId)
    .collect(Collectors.toList());

List<ProjectMember> allMembers = projectMemberMapper.selectList(
    new LambdaQueryWrapper<ProjectMember>()
        .in(ProjectMember::getProjectId, projectIds)
);

Map<Long, List<ProjectMember>> memberMap = allMembers.stream()
    .collect(Collectors.groupingBy(ProjectMember::getProjectId));

projects.forEach(project -> 
    project.setMembers(memberMap.getOrDefault(project.getId(), Collections.emptyList()))
);
```

#### 优化方案 3：使用 MyBatis Plus 关联查询

```java
// 优化方案 - 使用注解关联
@TableName("projects")
public class Project extends BaseEntity {
    // ...
    
    @TableField(exist = false)
    @TableField(typeHandler = ProjectMemberListTypeHandler.class)
    private List<ProjectMember> members;
}

// Mapper 中使用 @TableField(select = false) 避免自动查询
```

---

### 3. 分页查询优化

#### 使用游标分页（大数据量）

```java
// 传统分页 - 不适合大数据量
Page<Project> page = new Page<>(pageNum, pageSize);
Page<Project> result = projectMapper.selectPage(page, wrapper);

// 优化方案 - 游标分页
public PageResult<Project> listProjectsCursor(Long lastId, int limit) {
    LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
    if (lastId != null) {
        wrapper.gt(Project::getId, lastId);
    }
    wrapper.orderByAsc(Project::getId);
    wrapper.last("LIMIT " + limit);
    
    List<Project> projects = projectMapper.selectList(wrapper);
    return new PageResult<>(projects);
}
```

#### 只查询需要的字段

```java
// 优化前 - SELECT *
@Select("SELECT * FROM projects WHERE organization_id = #{orgId}")
List<Project> listByOrganization(@Param("orgId") Long orgId);

// 优化后 - 只查询需要的字段
@Select("SELECT id, name, description, status, created_at, updated_at " +
         "FROM projects WHERE organization_id = #{orgId}")
List<Project> listByOrganization(@Param("orgId") Long orgId);
```

---

### 4. 批量操作优化

#### 批量插入

```java
// 不好的做法 - 循环插入
for (Project project : projects) {
    projectMapper.insert(project);
}

// 优化方案 - 批量插入
// 使用 MyBatis Plus 批量插入
this.saveBatch(projects);
```

#### 批量更新

```java
// 不好的做法 - 循环更新
for (Long id : ids) {
    projectMapper.updateById(new Project().setId(id).setStatus("ACTIVE"));
}

// 优化方案 - 批量更新
LambdaUpdateWrapper<Project> wrapper = new LambdaUpdateWrapper<>();
wrapper.in(Project::getId, ids)
        .set(Project::getStatus, "ACTIVE");
projectMapper.update(null, wrapper);
```

---

### 5. 查询缓存优化

#### 使用 MyBatis Plus 二级缓存

```java
@Cacheable(value = "projects", key = "#orgId", unless = "#result == null || #result.isEmpty()")
public List<Project> listByOrganization(Long orgId) {
    return projectMapper.selectList(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getOrganizationId, orgId)
    );
}
```

#### 缓存失效策略

```java
@CacheEvict(value = "projects", key = "#project.organizationId")
public void updateProject(Project project) {
    projectMapper.updateById(project);
}

@CacheEvict(value = "projects", key = "#orgId")
public void deleteProjectsByOrganization(Long orgId) {
    projectMapper.delete(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getOrganizationId, orgId)
    );
}
```

---

## 🔧 实施步骤

### 第 1 步：分析慢查询

```bash
# 启用 PostgreSQL 慢查询日志
ALTER SYSTEM SET log_min_duration_statement = 100;
ALTER SYSTEM SET log_statement = 'all';

# 重启 PostgreSQL 或重新加载配置
SELECT pg_reload_conf();
```

### 第 2 步：运行测试并收集数据

```bash
# 运行应用并生成负载
# 使用 JMeter 或 k6 进行压力测试
```

### 第 3 步：分析慢查询日志

```sql
-- 查询慢查询统计
SELECT query, calls, total_time, mean_time, max_time
FROM pg_stat_statements
ORDER BY mean_time DESC
LIMIT 10;
```

### 第 4 步：应用优化建议

1. 添加缺失索引
2. 优化 N+1 查询
3. 优化分页查询
4. 添加缓存

### 第 5 步：验证优化效果

```sql
-- 查看优化后的查询性能
EXPLAIN ANALYZE SELECT * FROM projects WHERE organization_id = 1;
```

---

## 📈 优化效果预期

| 优化项 | 优化前 | 优化后 | 提升 |
|--------|--------|--------|------|
| 项目列表查询 | ? | ? | 预计 50%+ |
| 文档搜索 | ? | ? | 预计 70%+ |
| 变更请求列表 | ? | ? | 预计 40%+ |
| 用户查询 | ? | ? | 预计 60%+ |

---

## ⚠️ 注意事项

1. **索引影响写入性能**
   - 添加索引会影响 INSERT/UPDATE/DELETE 性能
   - 在低峰期添加索引
   - 监控索引大小

2. **缓存一致性**
   - 确保缓存失效逻辑正确
   - 使用合适的缓存过期时间
   - 监控缓存命中率

3. **分页大小**
   - 避免过大的分页大小（建议 ≤ 100）
   - 使用游标分页替代 OFFSET 分页

4. **事务隔离级别**
   - 使用合适的隔离级别
   - 避免长事务

---

**优化建议创建人**: Sisyphus
**最后更新**: 2026-05-10
