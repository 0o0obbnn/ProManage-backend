---
kind: 参考
status: 当前
updated: 2026-05-26
---

# ProManage 数据库 ER 模型

## 1. 实体关系图 (ER Diagram)

使用 Mermaid.js 语法展现系统核心实体及其关联关系（已与 Java 代码同步）。

```mermaid
erDiagram
    USER ||--o{ USER_ROLE : "拥有"
    ROLE ||--o{ USER_ROLE : "分配给"
    ROLE ||--o{ ROLE_PERMISSION : "拥有"
    PERMISSION ||--o{ ROLE_PERMISSION : "分配给"
    
    USER ||--o{ PROJECT : "负责人(Owner)"
    PROJECT ||--o{ PROJECT_MEMBER : "包含"
    USER ||--o{ PROJECT_MEMBER : "作为成员"
    ROLE ||--o{ PROJECT_MEMBER : "项目内角色"

    PROJECT ||--o{ DOCUMENT : "包含文档"
    USER ||--o{ DOCUMENT : "创建者"
    DOCUMENT ||--o{ DOCUMENT_VERSION : "拥有版本"
    USER ||--o{ DOCUMENT_VERSION : "版本创建者"

    USER {
        bigint id PK
        string username "用户名"
        string password "加密密码"
        string email "邮箱"
        string phone "手机号"
        string real_name "真实姓名"
        string avatar "头像URL"
        int status "状态(0-禁用, 1-启用, 2-锁定)"
        bigint department_id "部门ID"
        bigint organization_id "组织ID"
        string position "职位"
        timestamp last_login_time "最后登录时间"
        string last_login_ip "最后登录IP"
        bigint version "乐观锁版本"
        boolean deleted "逻辑删除"
        bigint deleted_by "删除人ID"
        bigint creator_id "创建人ID"
        bigint updater_id "更新人ID"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }

    ROLE {
        bigint id PK
        string role_name "角色名称"
        string role_code "角色编码"
        string description "角色描述"
        int sort "排序"
        int status "状态(0-正常, 1-禁用)"
        bigint version "乐观锁版本"
        boolean deleted "逻辑删除"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }

    PERMISSION {
        bigint id PK
        string permission_name "权限名称"
        string permission_code "权限编码"
        string type "类型(menu/button/api)"
        string url "API路径"
        string path "前端路由"
        string component "前端组件"
        string method "HTTP方法"
        bigint parent_id "父权限ID"
        int sort "排序"
        string icon "图标"
        int status "状态"
        boolean deleted "逻辑删除"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }

    PROJECT {
        bigint id PK
        string name "项目名称"
        string code "项目编码"
        string description "项目描述"
        int status "状态(1-进行中, 2-完成...)"
        bigint owner_id FK "负责人ID"
        bigint organization_id "组织ID"
        date start_date "开始日期"
        date end_date "结束日期"
        int priority "优先级"
        int progress "进度"
        string tags "标签"
        string cover_image "封面图"
        string icon "图标"
        string color "颜色"
        string type "项目类型"
        bigint version "乐观锁版本"
        boolean deleted "逻辑删除"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }

    DOCUMENT {
        bigint id PK
        string title "文档标题"
        string content "内容"
        string content_type "内容类型(markdown等)"
        string type "文档类型(PRD等)"
        int status "状态(0-草稿...)"
        bigint project_id FK "所属项目ID"
        bigint folder_id "文件夹ID"
        string file_url "附件URL"
        bigint file_size "文件大小"
        string current_version "当前版本号"
        int view_count "浏览次数"
        boolean is_template "是否模板"
        int priority "优先级"
        bigint reviewer_id "审核人ID"
        timestamp published_at "发布时间"
        timestamp archived_at "归档时间"
        bigint version "乐观锁版本"
        boolean deleted "逻辑删除"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }
```

---

## 2. 数据字典 (Data Dictionary)

### 2.1 用户管理模块

#### 用户表 (tb_user)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 用户ID |
| username | VARCHAR(50) | NOT NULL, UNIQUE | 用户名 |
| password | VARCHAR(255) | NOT NULL | 密码(BCrypt加密) |
| email | VARCHAR(100) | UNIQUE | 邮箱 |
| phone | VARCHAR(20) | - | 手机号 |
| real_name | VARCHAR(50) | - | 真实姓名 |
| avatar | VARCHAR(500) | - | 头像URL |
| status | INTEGER | DEFAULT 1 | 状态: 0-禁用, 1-启用, 2-锁定 |
| department_id | BIGINT | - | 部门ID |
| organization_id | BIGINT | - | 组织ID |
| position | VARCHAR(100) | - | 职位 |
| last_login_time | TIMESTAMP | - | 最后登录时间 |
| last_login_ip | VARCHAR(50) | - | 最后登录IP |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| deleted_by | BIGINT | - | 删除人ID |
| creator_id | BIGINT | - | 创建人ID |
| updater_id | BIGINT | - | 更新人ID |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

#### 角色表 (tb_role)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 角色ID |
| role_name | VARCHAR(50) | NOT NULL | 角色名称 |
| role_code | VARCHAR(50) | NOT NULL, UNIQUE | 角色编码 |
| description | VARCHAR(500) | - | 角色描述 |
| sort | INTEGER | DEFAULT 0 | 排序号 |
| status | INTEGER | DEFAULT 0 | 状态: 0-正常, 1-禁用 |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

#### 权限表 (tb_permission)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 权限ID |
| permission_name | VARCHAR(100) | NOT NULL | 权限名称 |
| permission_code | VARCHAR(100) | NOT NULL, UNIQUE | 权限编码 |
| type | VARCHAR(20) | DEFAULT 'api' | 类型: menu-菜单, button-按钮, api-接口 |
| url | VARCHAR(500) | - | API路径 (当type为api时) |
| path | VARCHAR(500) | - | 前端路由 (当type为menu时) |
| component | VARCHAR(500) | - | 前端组件 (当type为menu时) |
| method | VARCHAR(10) | - | HTTP方法 (当type为api时) |
| parent_id | BIGINT | DEFAULT 0 | 父权限ID, 0表示顶级权限 |
| sort | INTEGER | DEFAULT 0 | 排序号 |
| icon | VARCHAR(100) | - | 图标 |
| status | INTEGER | DEFAULT 0 | 状态: 0-正常, 1-禁用 |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

---

### 2.2 项目管理模块

#### 项目表 (tb_project)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 项目ID |
| name | VARCHAR(100) | NOT NULL | 项目名称 |
| code | VARCHAR(50) | NOT NULL, UNIQUE | 项目编码 |
| description | VARCHAR(1000) | - | 项目描述 |
| status | INTEGER | DEFAULT 1 | 状态: 1-进行中, 2-已完成, 3-已归档, 4-已暂停 |
| owner_id | BIGINT | NOT NULL, FK | 项目负责人ID |
| organization_id | BIGINT | - | 组织ID |
| start_date | DATE | - | 计划开始日期 |
| end_date | DATE | - | 计划结束日期 |
| priority | INTEGER | DEFAULT 2 | 优先级: 1-低, 2-中, 3-高, 4-紧急 |
| progress | INTEGER | DEFAULT 0 | 项目进度 (0-100) |
| tags | VARCHAR(500) | - | 项目标签 |
| cover_image | VARCHAR(500) | - | 项目封面图片URL |
| icon | VARCHAR(500) | - | 项目图标 |
| color | VARCHAR(20) | - | 项目颜色标识 |
| type | VARCHAR(50) | - | 项目类型: WEB, APP, SYSTEM, OTHER |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

#### 项目成员表 (tb_project_member)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 主键ID |
| project_id | BIGINT | NOT NULL, FK | 项目ID |
| user_id | BIGINT | NOT NULL, FK | 用户ID |
| role_id | BIGINT | NOT NULL, FK | 项目内角色ID |
| join_time | TIMESTAMP | DEFAULT NOW() | 加入时间 |
| status | INTEGER | DEFAULT 0 | 状态: 0-正常, 1-已退出 |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

---

### 2.3 文档管理模块

#### 文档表 (tb_document)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 文档ID |
| title | VARCHAR(200) | NOT NULL | 文档标题 |
| content | TEXT | - | 文档内容 |
| content_type | VARCHAR(20) | DEFAULT 'markdown' | 内容类型: markdown, html, rich_text |
| summary | VARCHAR(500) | - | 文档摘要 |
| type | VARCHAR(50) | NOT NULL | 文档类型: PRD, Design, API, Test, Other |
| status | INTEGER | DEFAULT 0 | 状态: 0-草稿, 1-审核中, 2-已发布, 3-已归档 |
| category_id | BIGINT | - | 分类ID |
| project_id | BIGINT | NOT NULL, FK | 所属项目ID |
| folder_id | BIGINT | DEFAULT 0 | 文件夹ID |
| file_url | VARCHAR(500) | - | 附件URL |
| file_size | BIGINT | - | 附件大小(字节) |
| current_version | VARCHAR(20) | DEFAULT '1.0.0' | 当前版本号 |
| view_count | INTEGER | DEFAULT 0 | 浏览次数 |
| is_template | BOOLEAN | DEFAULT FALSE | 是否为模板 |
| priority | INTEGER | DEFAULT 2 | 优先级: 1-低, 2-中, 3-高 |
| reviewer_id | BIGINT | - | 审核人ID |
| published_at | TIMESTAMP | - | 发布时间 |
| archived_at | TIMESTAMP | - | 归档时间 |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

#### 文档版本表 (tb_document_version)
| 字段名 | 类型 | 约束 | 备注 |
| :--- | :--- | :--- | :--- |
| id | BIGSERIAL | PRIMARY KEY | 版本ID |
| document_id | BIGINT | NOT NULL, FK | 文档ID |
| version_number | VARCHAR(20) | NOT NULL | 版本号 (Semantic Versioning) |
| title | VARCHAR(200) | - | 版本标题 |
| content | TEXT | - | 版本完整内容 |
| content_type | VARCHAR(20) | DEFAULT 'markdown' | 内容类型 |
| change_log | VARCHAR(1000) | - | 变更日志 |
| file_size | BIGINT | - | 文件大小 |
| file_url | VARCHAR(500) | - | 版本文件URL |
| content_hash | VARCHAR(100) | - | 内容哈希校验值 |
| is_current | BOOLEAN | DEFAULT FALSE | 是否为当前版本 |
| version | BIGINT | DEFAULT 1 | 乐观锁版本号 |
| deleted | BOOLEAN | DEFAULT FALSE | 逻辑删除标志 |
| created_at | TIMESTAMP | DEFAULT NOW() | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW() | 更新时间 |

---

## 3. 核心关联说明

1.  **RBAC 权限模型**: `tb_user` 与 `tb_role` 通过 `tb_user_role` 实现多对多关联；`tb_role` 与 `tb_permission` 通过 `tb_role_permission` 实现多对多关联。权限表支持树形结构（`parent_id`），涵盖了菜单、按钮和 API 级别。
2.  **增强的项目属性**: 相比原始设计，现在的项目表增加了进度追踪（`progress`）、优先级（`priority`）、封面图（`cover_image`）等业务字段，更符合现代项目管理需求。
3.  **文档版本化与预览**: 每一份文档记录都指向其最新的版本。`tb_document_version` 存储了内容的哈希值（`content_hash`）和内容类型（`content_type`），支持多版本回溯和不同格式（Markdown/HTML）的预览。
4.  **标准化审计字段 (Code Aligned)**: 统一使用 `created_at` 和 `updated_at` 作为时间戳字段名。所有表均包含 `version` (用于 MyBatis-Plus 乐观锁) 和 `deleted` (逻辑删除)，确保代码层面的 `BaseEntity` 能够无缝映射。
