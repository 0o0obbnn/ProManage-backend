---
title: "ProManage 项目全面修复与验证计划"
lifecycle: "archived"
authority: "shared"
---
# ProManage 项目全面修复与验证计划

**生成时间**: 2026-05-09
**项目**: ProManage - 智能项目管理系统
**评估依据**: 六维度并行评估报告

---

## 目录

1. [执行摘要](#执行摘要)
2. [问题总览](#问题总览)
3. [AI CLI 工具分工策略](#ai-cli-工具分工策略)
4. [阶段一：安全修复 (P0)](#阶段一安全修复-p0)
5. [阶段二：架构修复 (P1)](#阶段二架构修复-p1)
6. [阶段三：代码质量 (P2)](#阶段三代码质量-p2)
7. [阶段四：测试覆盖 (P3)](#阶段四测试覆盖-p3)
8. [验证方案](#验证方案)
9. [里程碑与时间表](#里程碑与时间表)
10. [风险评估](#风险评估)

---

## 执行摘要

### 当前状态

| 维度 | 评分 | 关键问题 |
|------|------|----------|
| 架构设计 | 7.2/10 | 文档与实现不匹配，多租户隔离缺失 |
| 后端代码 | 5.0/10 | 8个CRITICAL问题，测试覆盖率12% |
| 前端代码 | 7.0/10 | 2个CRITICAL问题，Store耦合UI |
| 安全性 | 5.5/10 | 4个CRITICAL安全漏洞 |
| 测试覆盖 | 12% | 远低于80%目标 |
| 文档完整 | 8.5/10 | 优秀 |

### 修复目标

- **安全性**: 评分提升至 8.5/10
- **代码质量**: 后端 7.5/10，前端 8.0/10
- **测试覆盖**: 达到 80% 最低要求
- **架构合规**: 实现多租户隔离，统一DTO模式

### 预计工期

**总计: 12-15个工作日** (基于多AI并行开发)

---

## 问题总览

### 严重程度统计

| 级别 | 数量 | 阻塞生产 |
|------|------|----------|
| CRITICAL | 8 | ✅ 是 |
| HIGH | 13 | ⚠️ 建议修复 |
| MEDIUM | 12 | ❌ 否 |
| LOW | 10 | ❌ 否 |

### 按模块分类

| 模块 | CRITICAL | HIGH | MEDIUM | 合计 |
|------|----------|------|--------|------|
| 后端-安全 | 4 | 7 | 2 | 13 |
| 后端-架构 | 2 | 3 | 4 | 9 |
| 后端-代码质量 | 1 | 1 | 3 | 5 |
| 前端-安全 | 2 | 2 | 2 | 6 |
| 前端-代码质量 | 0 | 2 | 4 | 6 |
| 测试 | 0 | 0 | 6 | 6 |

---

## AI CLI 工具分工策略

### 工具特性对比

| 工具 | 擅长领域 | 适用任务类型 |
|------|----------|--------------|
| **Claude Code** | 架构设计、代码审查、复杂重构 | 架构重构、安全修复、代码审查 |
| **Gemini CLI** | 快速编码、样板生成、API实现 | CRUD实现、DTO创建、测试用例 |
| **OpenCode** | 代码补全、小范围修复、bug修复 | 小改动、bug修复、类型替换 |
| **Codex** | 文档生成、注释补充、测试生成 | 文档完善、测试用例生成 |

### 分工原则

```
┌─────────────────────────────────────────────────────────────┐
│                    Claude Code (主导)                        │
│  • 架构设计决策                                              │
│  • 安全漏洞修复                                              │
│  • 复杂重构（多文件协调）                                    │
│  • 代码审查指导                                              │
└─────────────────────────────────────────────────────────────┘
                            ↓ 分解任务
┌─────────────────────────────────────────────────────────────┐
│                    Gemini CLI (执行层)                       │
│  • DTO/Entity 类生成                                         │
│  • Controller/Service 标准实现                               │
│  • 测试用例批量生成                                          │
│  • 配置文件修改                                              │
└─────────────────────────────────────────────────────────────┘
┌─────────────────────────────────────────────────────────────┐
│                    OpenCode (修复层)                         │
│  • 简单bug修复                                               │
│  • 类型替换（any → interface）                              │
│  • 导入语句整理                                              │
│  • 代码格式化                                                │
└─────────────────────────────────────────────────────────────┘
┌─────────────────────────────────────────────────────────────┐
│                    Codex (文档层)                            │
│  • JavaDoc 注释生成                                          │
│  • API文档更新                                               │
│  • 测试数据生成                                              │
│  • README 更新                                               │
└─────────────────────────────────────────────────────────────┘
```

---

## 阶段一：安全修复 (P0)

**目标**: 解除生产部署阻塞，修复所有CRITICAL安全漏洞
**工期**: 3-4天
**优先级**: 🔴 最高

---

### 1.1 后端安全修复

#### 任务 1.1.1: 添加认证速率限制

**问题描述**: 认证端点无速率限制，可被暴力破解攻击

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/SecurityConfig.java`
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/filter/RateLimitFilter.java` [新建]

**技术方案**:
```
┌──────────────────────────────────────────────────────────────┐
│  速率限制架构设计                                              │
├──────────────────────────────────────────────────────────────┤
│  1. 使用 Redis + 令牌桶算法                                   │
│  2. 拦截器模式: Filter → Controller                          │
│  3. 限制规则:                                                │
│     - 登录: 5次/分钟/IP                                       │
│     - 注册: 3次/小时/IP                                       │
│     - 密码重置: 3次/小时/IP                                   │
│  4. 响应: 429 Too Many Requests + Retry-After header         │
└──────────────────────────────────────────────────────────────┘
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 创建RateLimitFilter类骨架 | Claude Code | 30min |
| 2 | 实现Redis令牌桶逻辑 | Gemini CLI | 45min |
| 3 | 配置Filter注册到SecurityConfig | OpenCode | 15min |
| 4 | 添加单元测试 | Gemini CLI | 30min |
| 5 | 代码审查 | Claude Code | 20min |

**实现要点**:
```java
// RateLimitFilter.java 核心结构
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    @Autowired private RedisTemplate<String, String> redisTemplate;

    private static final String LOGIN_PREFIX = "rate_limit:login:";
    private static final int LOGIN_LIMIT = 5;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(1);

    @Override
    protected void doFilterInternal(HttpServletRequest request, ...) {
        String key = LOGIN_PREFIX + getClientIP(request);
        Long count = redisTemplate.opsForValue().increment(key);
        if (count == 1) {
            redisTemplate.expire(key, LOGIN_WINDOW);
        }
        if (count > LOGIN_LIMIT) {
            throw new RateLimitExceededException();
        }
    }
}
```

**验证方法**:
- 使用 JMeter 进行压力测试
- 验证超过限制后返回 429 状态码
- 检查 Redis 中正确存储计数

---

#### 任务 1.1.2: 修复Token黑名单哈希算法

**问题描述**: 使用`hashCode()`替代SHA-256，存在碰撞风险

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/TokenBlacklistService.java:181`

**技术方案**:
```java
// 当前代码 (错误)
private String generateTokenHash(String token) {
    return String.valueOf(token.hashCode()); // 32位，高碰撞
}

// 修复后
private String generateTokenHash(String token) {
    MessageDigest digest = MessageDigest.getInstance("SHA-256");
    byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(hash); // 256位，低碰撞
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 替换hashCode为SHA-256实现 | OpenCode | 10min |
| 2 | 添加必要的import语句 | OpenCode | 5min |
| 3 | 更新相关单元测试 | Gemini CLI | 20min |
| 4 | 验证哈希长度和格式 | Claude Code | 10min |

**验证方法**:
- 单元测试验证不同Token产生不同哈希
- 验证哈希长度为64个十六进制字符
- 性能测试确保无明显退化

---

#### 任务 1.1.3: 移除密码哈希日志

**问题描述**: 密码哈希前缀被记录到INFO级别日志

**涉及文件**:
- `backend/promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java:59-65`

**需要删除的代码**:
```java
// 删除这三行
log.info("DEBUG - username={}, dbPasswordIsNull={}, dbPasswordLength={}",
    username, dbPassword == null, dbPassword != null ? dbPassword.length() : 0);
if (dbPassword != null && dbPassword.length() > 0) {
    log.info("DEBUG - dbPasswordPrefix={}", dbPassword.substring(0, Math.min(20, dbPassword.length())));
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 删除日志语句 | OpenCode | 5min |
| 2 | 搜索类似密码日志 | Gemini CLI | 10min |
| 3 | 验证编译通过 | OpenCode | 5min |

**验证方法**:
- `mvn clean compile` 确保编译通过
- 运行认证相关测试
- 检查日志输出中无密码相关信息

---

#### 任务 1.1.4: 实现权限检查方法

**问题描述**: DocumentServiceImpl权限检查抛出"未实现"异常

**涉及文件**:
- `backend/promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java:1019-1035`
- `backend/promanage-service/src/main/java/com/promanage/service/impl/PermissionServiceImpl.java` [已存在实现]

**技术方案**:
```java
// 当前代码 (错误)
private boolean isProjectMember(Long projectId, Long userId) {
    throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "权限检查功能尚未实现");
}

// 修复后
@Autowired
private PermissionService permissionService;

private boolean isProjectMember(Long projectId, Long userId) {
    return permissionService.isProjectMember(projectId, userId);
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析PermissionServiceImpl可用方法 | Claude Code | 20min |
| 2 | 注入PermissionService依赖 | OpenCode | 10min |
| 3 | 替换三个权限检查方法 | Gemini CLI | 30min |
| 4 | 添加集成测试 | Gemini CLI | 30min |
| 5 | 测试文档CRUD流程 | Claude Code | 20min |

**验证方法**:
- 测试创建文档（项目成员）
- 测试访问其他组织文档（应拒绝）
- 测试删除文档（仅管理员）

---

#### 任务 1.1.5: 添加方法级授权注解

**问题描述**: 4个核心Controller缺少@PreAuthorize注解

**涉及文件**:
- `backend/promanage-api/src/main/java/com/promanage/api/controller/ProjectController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/SearchController.java`

**技术方案**:
```java
// 示例：ProjectController
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    @GetMapping
    @PreAuthorize("hasAuthority('project:read')")
    public Result<PageResult<Project>> listProjects(...) {}

    @PostMapping
    @PreAuthorize("hasAuthority('project:create')")
    public Result<Project> createProject(@Valid @RequestBody ProjectCreateRequest request) {}

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('project:update') or @permissionService.isProjectMember(#id, authentication.userId)")
    public Result<Project> updateProject(...) {}

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('project:delete') or @permissionService.isProjectAdmin(#id, authentication.userId)")
    public Result<Void> deleteProject(...) {}
}
```

**权限矩阵**:
```
┌──────────────┬─────────┬─────────┬─────────┬─────────┐
│   操作       │  Guest  │ Member  │ Manager │  Admin  │
├──────────────┼─────────┼─────────┼─────────┼─────────┤
│ 项目读取     │    ✅   │   ✅    │   ✅    │   ✅    │
│ 项目创建     │    ❌   │   ✅    │   ✅    │   ✅    │
│ 项目更新     │    ❌   │  仅本人  │  本项目  │   ✅    │
│ 项目删除     │    ❌    │   ❌   │  仅本人  │   ✅    │
└──────────────┴─────────┴─────────┴─────────┴─────────┘
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 设计权限注解矩阵 | Claude Code | 30min |
| 2 | ProjectController添加注解 | Gemini CLI | 40min |
| 3 | TaskController添加注解 | Gemini CLI | 40min |
| 4 | DocumentController添加注解 | Gemini CLI | 40min |
| 5 | SearchController添加注解 | Gemini CLI | 20min |
| 6 | 创建权限测试套件 | Gemini CLI | 60min |
| 7 | 验证所有端点 | Claude Code | 30min |

---

#### 任务 1.1.6: 添加安全响应头

**问题描述**: 缺少Content-Security-Policy等安全响应头

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/filter/SecurityHeadersFilter.java` [新建]
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/SecurityConfig.java`

**技术方案**:
```java
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) {
        // Content-Security-Policy
        response.setHeader("Content-Security-Policy",
            "default-src 'self'; " +
            "script-src 'self' 'nonce-{random}' https://cdn.jsdelivr.net; " +
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
            "img-src 'self' data: https:; " +
            "font-src 'self' https://fonts.gstatic.com; " +
            "connect-src 'self' https://*.example.com; " +
            "frame-src 'none'; " +
            "object-src 'none'");

        // 其他安全头
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        response.setHeader("X-XSS-Protection", "1; mode=block");

        filterChain.doFilter(request, response);
    }
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 创建SecurityHeadersFilter | Claude Code | 30min |
| 2 | 配置Filter注册 | OpenCode | 15min |
| 3 | 添加CSP nonce支持 | Gemini CLI | 30min |
| 4 | 创建测试验证响应头 | Gemini CLI | 20min |

---

#### 任务 1.1.7: 限制WebSocket允许的源

**问题描述**: WebSocket配置使用`setAllowedOrigins("*")`

**涉及文件**:
- `backend/promanage-api/src/main/java/com/promanage/api/config/WebSocketConfig.java:23`

**技术方案**:
```java
// 当前代码 (错误)
registry.addHandler(notificationWebSocketHandler, "/ws/notifications")
        .setAllowedOrigins("*");

// 修复后
@Value("${app.cors.allowed-origins}")
private String[] allowedOrigins;

registry.addHandler(notificationWebSocketHandler, "/ws/notifications")
        .setAllowedOrigins(allowedOrigins)
        .setAllowedMethods(HttpMethod.GET)
        .withSockJS();
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 修改WebSocketConfig | OpenCode | 10min |
| 2 | 更新application.yml配置 | OpenCode | 5min |
| 3 | 添加CORS测试 | Gemini CLI | 20min |

---

#### 任务 1.1.8: 移除硬编码凭证

**问题描述**: 配置文件包含硬编码的数据库密码、JWT密钥等

**涉及文件**:
- `backend/promanage-api/src/main/resources/application.yml`
- `backend/promanage-api/src/main/resources/application-dev.yml`
- `frontend/src/utils/storage.ts`

**技术方案**:
```yaml
# application.yml - 移除所有默认值
spring:
  datasource:
    url: ${DB_URL}  # 无默认值
    username: ${DB_USERNAME}  # 无默认值
    password: ${DB_PASSWORD}  # 无默认值

promanage:
  security:
    jwt:
      secret: ${JWT_SECRET}  # 无默认值，启动时验证
      expiration: ${JWT_EXPIRATION:86400000}
```

**启动验证器**:
```java
@Component
public class SecurityConfigurationValidator implements ApplicationRunner {
    @Value("${promanage.security.jwt.secret}")
    private String jwtSecret;

    @Override
    public void run(ApplicationArguments args) {
        if (jwtSecret.length() < 256 / 8) {
            throw new IllegalStateException(
                "JWT_SECRET must be at least 32 characters. Current: " + jwtSecret.length());
        }
        if (jwtSecret.contains("your-secret-key") ||
            jwtSecret.contains("change-me")) {
            throw new IllegalStateException(
                "JWT_SECRET appears to be a default value. Please set a strong secret.");
        }
    }
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 审查所有配置文件 | Claude Code | 20min |
| 2 | 移除默认凭证值 | OpenCode | 15min |
| 3 | 创建配置验证器 | Gemini CLI | 30min |
| 4 | 更新环境变量文档 | Codex | 20min |
| 5 | 测试启动验证 | Gemini CLI | 15min |

---

### 1.2 前端安全修复

#### 任务 1.2.1: 净化v-html内容

**问题描述**: v-html直接渲染服务器内容，存在XSS风险

**涉及文件**:
- `frontend/src/views/document/Detail.vue:80`
- `frontend/src/views/task/components/TaskDetailDrawer.vue:96`

**技术方案**:
```vue
<!-- 当前代码 (危险) -->
<div v-html="document.description"></div>

<!-- 修复后 -->
<script setup lang="ts">
import { sanitizeHtml } from '@/utils/security'
</script>

<template>
  <div v-html="sanitizeHtml(document.description)"></div>
</template>
```

**全面扫描和修复**:
```bash
# 扫描所有v-html使用
grep -r "v-html" frontend/src --include="*.vue"
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 扫描所有v-html使用 | Gemini CLI | 10min |
| 2 | 为每个v-html添加sanitizeHtml | Gemini CLI | 30min |
| 3 | 确认DOMPurify已导入 | OpenCode | 5min |
| 4 | 添加XSS测试用例 | Gemini CLI | 20min |

---

#### 任务 1.2.2: 移除硬编码加密密钥

**问题描述**: storage.ts有硬编码的加密密钥回退值

**涉及文件**:
- `frontend/src/utils/storage.ts:9`

**技术方案**:
```typescript
// 当前代码
const SECRET_KEY = import.meta.env.VITE_STORAGE_SECRET || 'promanage-secret-key-2024'

// 修复后
const SECRET_KEY = import.meta.env.VITE_STORAGE_SECRET

if (!SECRET_KEY || SECRET_KEY.length < 32) {
  throw new Error(
    'VITE_STORAGE_SECRET environment variable is required and must be at least 32 characters. ' +
    'Current length: ' + (SECRET_KEY?.length || 0)
  )
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 修改storage.ts移除回退值 | OpenCode | 10min |
| 2 | 添加启动验证逻辑 | Gemini CLI | 15min |
| 3 | 更新.env.example添加密钥 | OpenCode | 5min |
| 4 | 更新文档说明 | Codex | 15min |

---

#### 任务 1.2.3: 修复WebSocket Token传递

**问题描述**: Token通过URL查询参数传递，会被记录到日志

**涉及文件**:
- `frontend/src/utils/websocket-client.ts:56`
- `backend/promanage-api/src/main/java/com/promanage/api/handler/NotificationWebSocketHandler.java`

**技术方案**:
```typescript
// 方案1: 使用WebSocket子协议
const ws = new WebSocket(url, ['jwt-token', token])

// 方案2: 连接后发送认证消息
const ws = new WebSocket(url)
ws.onopen = () => {
  ws.send(JSON.stringify({
    type: 'auth',
    token: token
  }))
}
```

**后端处理**:
```java
@Override
public void afterConnectionEstablished(WebSocketSession session) throws Exception {
    String token = session.getHandshakeHeaders().getFirst("Sec-WebSocket-Protocol");
    // 或从第一条消息获取
    if (!jwtTokenProvider.validateToken(token)) {
        session.close(CloseStatus.NOT_ACCEPTABLE);
        return;
    }
    // 连接成功
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 修改前端WebSocket客户端 | Claude Code | 30min |
| 2 | 修改后端Handler认证逻辑 | Gemini CLI | 30min |
| 3 | 添加WebSocket认证测试 | Gemini CLI | 20min |
| 4 | 验证URL中无Token | Claude Code | 10min |

---

### 1.3 安全修复验证

**验证清单**:
```
□ 速率限制生效（使用JMeter测试）
□ Token黑名单使用SHA-256
□ 日志中无密码相关信息
□ 文档权限检查正常工作
□ 所有Controller有@PreAuthorize
□ 安全响应头存在
□ WebSocket源被限制
□ 配置文件无硬编码凭证
□ 所有v-html经过sanitizeHtml
□ 加密密钥从环境变量读取
□ WebSocket Token不在URL中
```

**自动化测试**:
```bash
# 运行安全测试套件
npm run test:security
mvn test -Dtest=*SecurityTest

# OWASP ZAP 扫描
zap-cli quick-scan --self-contained http://localhost:5173
```

---

## 阶段二：架构修复 (P1)

**目标**: 实现多租户隔离，统一DTO模式
**工期**: 2-3天
**优先级**: 🟠 高

---

### 2.1 多租户隔离实现

#### 任务 2.1.1: 创建租户上下文

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/tenant/TenantContext.java` [新建]
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/tenant/TenantContextHolder.java` [新建]

**技术方案**:
```java
public class TenantContext {
    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();

    public static void setTenantId(Long tenantId) {
        TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        return TENANT_ID.get();
    }

    public static void clear() {
        TENANT_ID.remove();
    }
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 设计租户上下文结构 | Claude Code | 20min |
| 2 | 实现TenantContext | Gemini CLI | 15min |
| 3 | 实现TenantContextHolder | Gemini CLI | 15min |
| 4 | 添加单元测试 | Gemini CLI | 20min |

---

#### 任务 2.1.2: 实现租户拦截器

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/tenant/TenantInterceptor.java` [新建]
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/WebConfig.java`

**技术方案**:
```java
@Component
public class TenantInterceptor implements HandlerInterceptor {
    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Override
    public boolean preHandle(HttpServletRequest request,
                            HttpServletResponse response,
                            Object handler) {
        String token = extractToken(request);
        if (token != null) {
            Long organizationId = jwtTokenProvider.getOrganizationId(token);
            TenantContext.setTenantId(organizationId);
        }
        return true;
    }

    @Override
    public void afterCompletion(...) {
        TenantContext.clear();
    }
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 从JWT提取organizationId | Gemini CLI | 20min |
| 2 | 实现拦截器 | Gemini CLI | 20min |
| 3 | 配置拦截器链 | OpenCode | 10min |
| 4 | 添加集成测试 | Gemini CLI | 30min |

---

#### 任务 2.1.3: 配置MyBatisPlus租户拦截器

**涉及文件**:
- `backend/promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/MyBatisPlusConfig.java`

**技术方案**:
```java
@Bean
public MybatisPlusInterceptor mybatisPlusInterceptor() {
    MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

    // 租户拦截器
    TenantLineInnerInterceptor tenantInterceptor = new TenantLineInnerInterceptor(
        new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(TenantContext.getTenantId());
            }

            @Override
            public String getTenantIdColumn() {
                return "organization_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                // 忽略不需要租户隔离的表
                return IGNORED_TABLES.contains(tableName);
            }
        }
    );
    interceptor.addInnerInterceptor(tenantInterceptor);

    return interceptor;
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 配置MyBatisPlus拦截器 | Claude Code | 30min |
| 2 | 定义忽略表列表 | Gemini CLI | 10min |
| 3 | 添加SQL日志验证 | Gemini CLI | 15min |
| 4 | 创建租户隔离测试 | Gemini CLI | 30min |

---

#### 任务 2.1.4: 数据库行级安全

**涉及文件**:
- `database_migrations/007_add_row_level_security.sql` [新建]

**技术方案**:
```sql
-- 启用行级安全
ALTER TABLE projects ENABLE ROW LEVEL SECURITY;
ALTER TABLE tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE documents ENABLE ROW LEVEL SECURITY;

-- 创建策略
CREATE POLICY tenant_isolation_policy ON projects
    USING (organization_id = current_setting('app.current_tenant')::bigint);

CREATE POLICY tenant_isolation_policy ON tasks
    USING (organization_id = current_setting('app.current_tenant')::bigint);

-- 应用策略
ALTER TABLE projects FORCE ROW LEVEL SECURITY;
ALTER TABLE tasks FORCE ROW LEVEL SECURITY;
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 设计RLS策略 | Claude Code | 20min |
| 2 | 生成SQL迁移脚本 | Gemini CLI | 15min |
| 3 | 更新TenantInterceptor设置参数 | OpenCode | 10min |
| 4 | 验证跨租户访问被拒绝 | Gemini CLI | 20min |

---

### 2.2 DTO统一化

#### 任务 2.2.1: 创建响应DTO

**需要创建的DTO**:
```
backend/promanage-dto/src/main/java/com/promanage/dto/response/
├── ProjectResponse.java
├── TaskResponse.java
├── DocumentResponse.java
├── TagResponse.java
├── NotificationResponse.java
└── ...
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析所有直接返回实体的Controller | Gemini CLI | 30min |
| 2 | 生成Response DTO类 | Gemini CLI | 60min |
| 3 | 添加字段验证注解 | Gemini CLI | 30min |
| 4 | 创建转换工具类 | Gemini CLI | 45min |

---

#### 任务 2.2.2: 更新Controller使用DTO

**涉及文件**:
- `backend/promanage-api/src/main/java/com/promanage/api/controller/TagController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/NotificationController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | TagController返回TagResponse | Gemini CLI | 20min |
| 2 | NotificationController返回NotificationResponse | Gemini CLI | 20min |
| 3 | TaskController返回TaskResponse | Gemini CLI | 30min |
| 4 | 更新相关单元测试 | Gemini CLI | 40min |

---

### 2.3 架构修复验证

**验证清单**:
```
□ TenantContext正确设置和清除
□ 拦截器从JWT提取租户ID
□ MyBatisPlus自动注入租户条件
□ SQL日志显示organization_id过滤
□ 跨租户访问被拒绝
□ 所有Controller返回DTO而非实体
□ DTO映射正确
```

---

## 阶段三：代码质量 (P2)

**目标**: 提升代码可维护性，解耦组件
**工期**: 3-4天
**优先级**: 🟡 中

---

### 3.1 后端代码质量

#### 任务 3.1.1: 修复Controller层架构违规

**问题描述**: TaskController直接注入Mapper

**涉及文件**:
- `backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 移除Mapper依赖 | OpenCode | 10min |
| 2 | 添加Service方法 | Gemini CLI | 30min |
| 3 | 更新Controller调用 | OpenCode | 20min |
| 4 | 验证业务逻辑在Service层 | Claude Code | 20min |

---

#### 任务 3.1.2: 添加@Transactional(readOnly=true)

**涉及文件**: 所有只读Service方法

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 扫描所有只读方法 | Gemini CLI | 15min |
| 2 | 添加@Transactional(readOnly=true) | Gemini CLI | 60min |
| 3 | 验证数据库性能提升 | Gemini CLI | 20min |

---

#### 任务 3.1.3: 拆分大型Service类

**涉及文件**:
- `DocumentServiceImpl.java` (1173行)
- `TaskServiceImpl.java` (934行)
- `TestCaseServiceImpl.java` (933行)

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析DocumentServiceImpl职责 | Claude Code | 30min |
| 2 | 设计拆分方案 | Claude Code | 30min |
| 3 | 提取DocumentPermissionService | Gemini CLI | 45min |
| 4 | 提取DocumentVersionService | Gemini CLI | 45min |
| 5 | 更新依赖注入 | OpenCode | 30min |
| 6 | 运行测试验证 | Gemini CLI | 30min |

---

### 3.2 前端代码质量

#### 任务 3.2.1: 解耦Store与UI组件

**涉及文件**: 所有6个Store

**技术方案**:
```typescript
// 当前代码 (耦合)
import { message } from 'ant-design-vue'

export const useProjectStore = defineStore('project', () => {
  async function createProject(data: ProjectCreateRequest) {
    try {
      const result = await projectApi.create(data)
      message.success('项目创建成功')  // 直接使用UI组件
      return result
    } catch (error) {
      message.error(error.message)
      throw error
    }
  }
})

// 修复后 (解耦)
export const useProjectStore = defineStore('project', () => {
  async function createProject(data: ProjectCreateRequest) {
    const result = await projectApi.create(data)
    return result  // 仅返回结果，由UI层处理消息
  }
})
```

**创建通知服务**:
```typescript
// frontend/src/services/notification.ts
import { message } from 'ant-design-vue'

export const showSuccess = (msg: string) => message.success(msg)
export const showError = (msg: string) => message.error(msg)
export const showWarning = (msg: string) => message.warning(msg)
export const showInfo = (msg: string) => message.info(msg)
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 创建NotificationService | Claude Code | 20min |
| 2 | 重构project store | Gemini CLI | 30min |
| 3 | 重构task store | Gemini CLI | 30min |
| 4 | 重构document store | Gemini CLI | 30min |
| 5 | 重构notification store | Gemini CLI | 30min |
| 6 | 重构analytics store | Gemini CLI | 30min |
| 7 | 重构test store | Gemini CLI | 30min |
| 8 | 更新所有View使用NotificationService | Gemini CLI | 60min |
| 9 | 添加测试验证 | Gemini CLI | 40min |

---

#### 任务 3.2.2: 修复直接状态变更

**涉及文件**:
- `frontend/src/stores/modules/notification.ts`

**技术方案**:
```typescript
// 当前代码 (直接变更)
function markAsRead(id: string) {
  const notification = notifications.value.find(n => n.id === id)
  if (notification) {
    notification.isRead = true  // 直接变更
  }
}

// 修复后 (不可变更新)
function markAsRead(id: string) {
  notifications.value = notifications.value.map(n =>
    n.id === id ? { ...n, isRead: true } : n
  )
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 扫描所有直接状态变更 | Gemini CLI | 15min |
| 2 | 替换为不可变更新模式 | Gemini CLI | 45min |
| 3 | 验证响应性保持 | Gemini CLI | 20min |

---

#### 任务 3.2.3: 替换any类型

**涉及文件**:
- `frontend/src/stores/modules/task.ts`
- `frontend/src/stores/modules/document.ts`
- `frontend/src/stores/modules/analytics.ts`
- `frontend/src/stores/modules/notification.ts`

**需要创建的类型**:
```typescript
// frontend/src/types/requests.ts
export interface SprintCreateRequest {
  name: string
  projectId: number
  startDate?: string
  endDate?: string
}

export interface SubTaskCreateRequest {
  title: string
  description?: string
  assigneeId?: number
  dueDate?: string
}

export interface DocumentUploadParams {
  folderId?: string
  tags?: string[]
  isConfidential?: boolean
}
```

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 扫描所有any使用 | Gemini CLI | 10min |
| 2 | 创建缺失的类型定义 | Gemini CLI | 30min |
| 3 | 替换所有any为具体类型 | OpenCode | 60min |
| 4 | 验证类型检查通过 | OpenCode | 15min |

---

#### 任务 3.2.4: 统一使用SecureStorage

**涉及文件**:
- `frontend/src/api/request.ts`
- `frontend/src/stores/modules/user.ts`
- `frontend/src/utils/tokenRefreshManager.ts`
- 其他直接使用localStorage的文件

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 扫描所有localStorage使用 | Gemini CLI | 10min |
| 2 | 替换敏感数据为SecureStorage | Gemini CLI | 45min |
| 3 | 验证加解密正常 | Gemini CLI | 20min |

---

#### 任务 3.2.5: 拆分大型前端文件

**涉及文件**:
- `frontend/src/views/document/index.vue` (973行)
- `frontend/src/stores/modules/task.ts` (696行)

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析document/index.vue结构 | Claude Code | 20min |
| 2 | 提取DocumentToolbar组件 | Gemini CLI | 30min |
| 3 | 提取DocumentGridView组件 | Gemini CLI | 30min |
| 4 | 提取DocumentListView组件 | Gemini CLI | 30min |
| 5 | 更新主组件引用 | OpenCode | 15min |
| 6 | 拆分task store | Gemini CLI | 60min |
| 7 | 验证功能正常 | Gemini CLI | 20min |

---

### 3.3 代码质量验证

**验证清单**:
```
□ Controller无Mapper依赖
□ 只读方法有@Transactional(readOnly=true)
□ Service类文件<800行
□ Store无UI组件导入
□ 无直接状态变更
□ 无any类型（除特殊场景）
□ localStorage一致使用SecureStorage
□ Vue组件文件<800行
□ TypeScript编译无错误
```

---

## 阶段四：测试覆盖 (P3)

**目标**: 达到80%测试覆盖率
**工期**: 4-5天
**优先级**: 🟢 中低

---

### 4.1 测试基础设施

#### 任务 4.1.1: 配置JaCoCo

**涉及文件**:
- `backend/pom.xml`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 添加JaCoCo插件配置 | Gemini CLI | 15min |
| 2 | 设置80%最低阈值 | Gemini CLI | 10min |
| 3 | 配置排除规则 | OpenCode | 10min |
| 4 | 验证覆盖率报告生成 | Gemini CLI | 15min |

---

#### 任务 4.1.2: 提升前端测试阈值

**涉及文件**:
- `frontend/vitest.config.ts`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 更新coverage thresholds | OpenCode | 5min |
| 2 | 从40%提升到80% | OpenCode | 2min |

---

### 4.2 后端测试补充

#### 任务 4.2.1: 核心Service测试

**需要测试的Service**:
- `AuthServiceImpl` - 最高优先级
- `ChangeRequestServiceImpl`
- `TestCaseServiceImpl`
- `PasswordServiceImpl`
- `RoleServiceImpl`
- `OrganizationServiceImpl`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析现有测试模式 | Claude Code | 20min |
| 2 | 生成AuthServiceImpl测试 | Gemini CLI | 90min |
| 3 | 生成ChangeRequestServiceImpl测试 | Gemini CLI | 60min |
| 4 | 生成TestCaseServiceImpl测试 | Gemini CLI | 60min |
| 5 | 生成PasswordServiceImpl测试 | Gemini CLI | 45min |
| 6 | 生成RoleServiceImpl测试 | Gemini CLI | 45min |
| 7 | 生成OrganizationServiceImpl测试 | Gemini CLI | 45min |
| 8 | 验证所有测试通过 | Gemini CLI | 30min |

---

#### 任务 4.2.2: Controller集成测试

**需要测试的Controller**:
- `ProjectController`
- `TaskController`
- `UserController`
- `ChangeRequestController`
- `NotificationController`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析AuthControllerTest模式 | Claude Code | 15min |
| 2 | 生成ProjectControllerTest | Gemini CLI | 60min |
| 3 | 生成TaskControllerTest | Gemini CLI | 60min |
| 4 | 生成UserControllerTest | Gemini CLI | 45min |
| 5 | 生成ChangeRequestControllerTest | Gemini CLI | 45min |
| 6 | 生成NotificationControllerTest | Gemini CLI | 45min |
| 7 | 验证所有测试通过 | Gemini CLI | 30min |

---

### 4.3 前端测试补充

#### 任务 4.3.1: API层测试

**需要测试的模块**:
- `api/request.ts` - 拦截器、错误处理、刷新逻辑
- `api/modules/auth.ts`
- `api/modules/project.ts`
- `api/modules/task.ts`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析现有API测试模式 | Claude Code | 15min |
| 2 | 生成request.ts测试 | Gemini CLI | 60min |
| 3 | 生成auth API测试 | Gemini CLI | 45min |
| 4 | 生成project API测试 | Gemini CLI | 45min |
| 5 | 生成task API测试 | Gemini CLI | 45min |
| 6 | 验证所有测试通过 | Gemini CLI | 30min |

---

#### 任务 4.3.2: Store测试

**需要测试的Store**:
- `stores/modules/task.ts`
- `stores/modules/document.ts`
- `stores/modules/analytics.ts`
- `stores/modules/test.ts`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析user.test.ts模式 | Claude Code | 15min |
| 2 | 生成task store测试 | Gemini CLI | 60min |
| 3 | 生成document store测试 | Gemini CLI | 60min |
| 4 | 生成analytics store测试 | Gemini CLI | 45min |
| 5 | 生成test store测试 | Gemini CLI | 45min |
| 6 | 验证所有测试通过 | Gemini CLI | 30min |

---

#### 任务 4.3.3: View组件测试

**需要测试的视图**:
- `views/project/index.vue`
- `views/task/index.vue`
- `views/dashboard/index.vue`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析现有组件测试模式 | Claude Code | 15min |
| 2 | 生成project视图测试 | Gemini CLI | 60min |
| 3 | 生成task视图测试 | Gemini CLI | 60min |
| 4 | 生成dashboard视图测试 | Gemini CLI | 45min |
| 5 | 验证所有测试通过 | Gemini CLI | 30min |

---

#### 任务 4.3.4: E2E测试优化

**涉及文件**:
- `frontend/e2e/auth.spec.ts`
- `frontend/e2e/basic.spec.ts`

**AI CLI 任务分配**:

| 步骤 | 任务 | AI工具 | 预计时间 |
|------|------|--------|----------|
| 1 | 分析现有E2E测试 | Claude Code | 15min |
| 2 | 替换waitForTimeout为确定性等待 | Gemini CLI | 60min |
| 3 | 修复失败的测试 | Gemini CLI | 45min |
| 4 | 添加更多E2E场景 | Gemini CLI | 90min |

---

### 4.4 测试覆盖验证

**验证清单**:
```
□ JaCoCo报告生成
□ 整体覆盖率≥80%
□ 核心业务逻辑100%覆盖
□ 所有新测试通过
□ 无flaky测试
□ E2E测试稳定
```

---

## 验证方案

### 自动化验证流程

```bash
#!/bin/bash
# verify-all.sh - 完整验证脚本

set -e

echo "=== 1. 代码质量检查 ==="
cd backend
mvn checkstyle:check
cd ../frontend
npm run lint
cd ..

echo "=== 2. 类型检查 ==="
cd backend
mvn compile
cd ../frontend
npm run type-check
cd ..

echo "=== 3. 单元测试 ==="
cd backend
mvn test
cd ../frontend
npm run test:run
cd ..

echo "=== 4. 测试覆盖率 ==="
cd backend
mvn jacoco:report
# 检查覆盖率≥80%
cd ../frontend
npm run test:coverage
# 检查覆盖率≥80%
cd ..

echo "=== 5. 集成测试 ==="
cd backend
mvn verify
cd ..

echo "=== 6. E2E测试 ==="
cd frontend
npm run test:e2e
cd ..

echo "=== 7. 安全扫描 ==="
# OWASP Dependency Check
mvn org.owasp:dependency-check-maven:check

# npm audit
npm audit

echo "=== 8. 构建验证 ==="
cd backend
mvn clean package -DskipTests
cd ../frontend
npm run build
cd ..

echo "✅ 所有验证通过!"
```

### 手动验证清单

#### 安全验证
```
□ 使用Burp Suite进行渗透测试
□ 验证速率限制（尝试100次登录）
□ 验证Token黑名单（登出后重用Token）
□ 验证XSS防护（尝试注入脚本）
□ 验证跨租户隔离（Organzation A访问Organization B数据）
□ 验证权限控制（Guest尝试Admin操作）
□ 检查响应头存在安全头
□ 检查WebSocket连接不在URL中包含Token
□ 检查配置文件无硬编码凭证
```

#### 功能验证
```
□ 用户注册/登录流程
□ 项目创建/编辑/删除
□ 任务分配和状态流转
□ 文档上传/下载/版本控制
□ 变更请求审批流程
□ 测试用例管理
□ 通知接收和WebSocket
□ 搜索功能
□ 数据导出
```

#### 性能验证
```
□ API响应时间P95<300ms
□ 页面加载时间<3秒
□ 并发500用户无错误
□ 数据库连接池正常
□ Redis缓存命中
```

---

## 里程碑与时间表

### 甘特图

```
┌─────────────────────────────────────────────────────────────────┐
│                     12天修复计划                                  │
├──────────┬──────────┬──────────┬──────────┬──────────┬─────────┤
│   Day 1-3│  Day 4-6 │  Day 7-9 │ Day 10-12│  Day 13-15│  Day 16 │
├──────────┼──────────┼──────────┼──────────┼──────────┼─────────┤
│ 阶段一:  │ 阶段二:  │ 阶段三:  │ 阶段四:  │  缓冲期  │  验收   │
│ 安全修复 │ 架构修复 │ 代码质量 │ 测试覆盖 │  和修复  │         │
├──────────┼──────────┼──────────┼──────────┼──────────┼─────────┤
│ ┌────┐   │ ┌────┐   │ ┌────┐   │ ┌────┐   │ ┌────┐   │ ┌────┐  │
│ │C1  │   │ │2.1 │   │ │3.1 │   │ │4.1 │   │ │Bug │   │ │Final│  │
│ │C2  │   │ │2.2 │   │ │3.2 │   │ │4.2 │   │ │Fix │   │ │Check│  │
│ │C3  │   │ └────┘   │ └────┘   │ │4.3 │   │ └────┘   │ └────┘  │
│ │C4  │   │          │          │ │4.4 │   │          │         │
│ │C5  │   │          │          │ └────┘   │          │         │
│ │C6  │   │          │          │          │          │         │
│ │C7  │   │          │          │          │          │         │
│ │C8  │   │          │          │          │          │         │
│ └────┘   │          │          │          │          │         │
└──────────┴──────────┴──────────┴──────────┴──────────┴─────────┘
```

### 每日任务分解

**Day 1** - Claude Code主导
- [ ] 任务1.1.1: 添加认证速率限制
- [ ] 任务1.1.2: 修复Token黑名单哈希

**Day 2** - Gemini CLI主导
- [ ] 任务1.1.3: 移除密码日志
- [ ] 任务1.1.4: 实现权限检查
- [ ] 任务1.1.5: 添加方法级授权 (部分)

**Day 3** - Gemini CLI主导
- [ ] 任务1.1.5: 添加方法级授权 (完成)
- [ ] 任务1.1.6: 添加安全响应头
- [ ] 任务1.1.7: 限制WebSocket源
- [ ] 任务1.1.8: 移除硬编码凭证

**Day 4** - Claude Code主导
- [ ] 任务1.2.1: 净化v-html内容
- [ ] 任务1.2.2: 移除加密密钥回退
- [ ] 任务1.2.3: 修复WebSocket认证
- [ ] 任务2.1.1: 创建租户上下文

**Day 5** - Gemini CLI主导
- [ ] 任务2.1.2: 实现租户拦截器
- [ ] 任务2.1.3: 配置MyBatisPlus拦截器
- [ ] 任务2.1.4: 数据库RLS

**Day 6** - Gemini CLI主导
- [ ] 任务2.2.1: 创建响应DTO
- [ ] 任务2.2.2: 更新Controller

**Day 7-8** - Gemini CLI主导
- [ ] 任务3.1: 后端代码质量
- [ ] 任务3.2.1: 解耦Store与UI

**Day 9** - OpenCode主导
- [ ] 任务3.2.2: 修复状态变更
- [ ] 任务3.2.3: 替换any类型
- [ ] 任务3.2.4: 统一SecureStorage

**Day 10-11** - Gemini CLI主导
- [ ] 任务4.1: 测试基础设施
- [ ] 任务4.2: 后端测试补充

**Day 12** - Gemini CLI主导
- [ ] 任务4.3: 前端测试补充

**Day 13-15** - Claude Code主导
- [ ] Bug修复
- [ ] 性能优化
- [ ] 文档更新

**Day 16** - 全员验收
- [ ] 完整验证
- [ ] 发布准备

---

## 风险评估

### 高风险项

| 风险 | 影响 | 概率 | 缓解措施 |
|------|------|------|----------|
| 多租户隔离破坏现有功能 | 高 | 中 | 充分测试，分阶段上线 |
| DTO转换导致数据丢失 | 高 | 低 | 完整的字段映射验证 |
| Store解耦影响UI | 中 | 中 | 逐步迁移，保持兼容 |
| 测试补充工作量超预期 | 中 | 高 | 优先核心模块，接受80% |

### 依赖关系

```
阶段一 (安全) ← 独立，可立即开始
     ↓
阶段二 (架构) ← 依赖多租户设计确认
     ↓
阶段三 (质量) ← 可与阶段二并行
     ↓
阶段四 (测试) ← 依赖前面代码稳定
```

### 回滚计划

每个阶段完成后创建Git标签：
- `phase1-security-complete`
- `phase2-architecture-complete`
- `phase3-quality-complete`
- `phase4-testing-complete`

如需回滚：
```bash
git checkout phaseX-xxxx-complete
```

---

## 附录

### A. 文件清单

#### 需要修改的文件统计
- 后端Java文件: ~50个
- 前端Vue/TS文件: ~35个
- 配置文件: ~8个
- 新建文件: ~20个

#### 关键文件路径索引
```
backend/
├── promanage-infrastructure/
│   ├── security/
│   │   ├── SecurityConfig.java
│   │   ├── TokenBlacklistService.java
│   │   └── JwtTokenProvider.java
│   ├── tenant/ [新建目录]
│   │   ├── TenantContext.java [新建]
│   │   ├── TenantInterceptor.java [新建]
│   │   └── TenantLineHandler.java [内部类]
│   ├── filter/
│   │   ├── RateLimitFilter.java [新建]
│   │   └── SecurityHeadersFilter.java [新建]
│   └── config/
│       ├── MyBatisPlusConfig.java
│       └── WebConfig.java
├── promanage-service/impl/
│   ├── AuthServiceImpl.java
│   ├── DocumentServiceImpl.java
│   └── PermissionServiceImpl.java
├── promanage-api/controller/
│   ├── AuthController.java
│   ├── ProjectController.java
│   ├── TaskController.java
│   └── ...
└── resources/
    ├── application.yml
    └── application-dev.yml

frontend/
├── src/
│   ├── views/
│   │   ├── document/Detail.vue
│   │   └── task/components/TaskDetailDrawer.vue
│   ├── stores/modules/
│   │   ├── project.ts
│   │   ├── task.ts
│   │   └── ...
│   ├── utils/
│   │   ├── storage.ts
│   │   └── websocket-client.ts
│   └── api/
│       └── request.ts
└── vitest.config.ts
```

### B. AI CLI命令参考

#### Claude Code
```bash
# 架构设计
claude-code "设计多租户隔离架构，考虑MyBatisPlus拦截器方案"

# 代码审查
claude-code --review backend/promanage-service/src/main/java/com/promanage/service/impl/

# 复杂重构
claude-code "重构DocumentServiceImpl，提取权限和版本管理为独立服务"
```

#### Gemini CLI
```bash
# 批量生成测试
gemini-cli "为所有未测试的Controller生成集成测试，参考AuthControllerTest模式"

# 代码生成
gemini-cli "创建SprintRequest、SubTaskRequest等DTO类，包含验证注解"

# 文件修改
gemini-cli --edit backend/promanage-api/controller/TaskController.java "添加@PreAuthorize注解"
```

#### OpenCode
```bash
# 快速修复
opencode "替换storage.ts中的硬编码密钥为环境变量读取"

# 类型替换
opencode --frontend --replace-any task.ts document.ts

# 格式化
opencode --format backend/promanage-service/src/main/java/com/promanage/service/impl/
```

#### Codex
```bash
# 文档生成
codex --javadoc backend/promanage-service/src/main/java/com/promanage/service/

# 测试数据
codex --generate-test-data --count 100 --output tests/fixtures/

# README更新
codex --update-readme --include-security --include-testing
```

### C. 验证脚本

#### 快速验证脚本
```bash
#!/bin/bash
# quick-verify.sh

echo "快速验证..."

# 编译检查
mvn clean compile -q
npm run type-check -q

# 代码规范
mvn checkstyle:check -q
npm run lint -q

# 快速测试
mvn test -Dtest=*SecurityTest -q
npm run test:unit -q

echo "✅ 快速验证通过"
```

#### 完整验证脚本
(见上文 verify-all.sh)

### D. 联系方式与支持

**技术问题**:
- 架构决策: 使用Claude Code
- 代码实现: 使用Gemini CLI
- 快速修复: 使用OpenCode

**进度跟踪**:
- 每日站会: 晚9点
- 问题上报: 项目Issues
- 紧急联系: [待填写]

---

**文档版本**: v1.0
**最后更新**: 2026-05-09
**状态**: 待审批
