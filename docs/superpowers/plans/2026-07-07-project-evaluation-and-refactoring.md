# Project Evaluation and Refactoring Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 呈现针对当前项目的全面评估事实与证据链，并提供针对阻碍项目合规与构建的违规项的修复计划。

**Architecture:** 
1. **构建修复**：修复 `pmd-ruleset.xml` 中因为 PMD 版本升级导致的无效规则配置。
2. **契约重构准备**：引入 Spring 6 的 `ProblemDetail` 处理异常，逐步剥离 `Result<T>` 统一包装，遵循 ADR 0004。
3. **架构重组筹备**：由于 ADR 0003 的重构规模过大，目前保留 Known-issue 状态。

**Tech Stack:** Java 21, Spring Boot 3.5.6, PMD 7.0.0, Spring Web (ProblemDetail)

---

### Task 1: 修复 PMD 配置

**Files:**
- Modify: `pmd-ruleset.xml` (或是 target 实际对应的 source ruleset file, 我们假设是 promanage-backend/pmd-ruleset.xml )

- [ ] **Step 1: 运行测试验证失败**

Run: `mvn pmd:check`
Expected: FAIL (Error while parsing rule reference)

- [ ] **Step 2: 修改 pmd-ruleset.xml 以适配 PMD 7**

```xml
        <!-- Replace old rule references with PMD 7 valid references -->
        <rule ref="category/java/design.xml/NcssCount">
            <properties>
                <property name="methodReportLevel" value="150"/>
                <property name="classReportLevel" value="1000"/>
            </properties>
        </rule>
```

- [ ] **Step 3: 运行验证**

Run: `mvn pmd:check`
Expected: PASS 

- [ ] **Step 4: Commit**

```bash
git add pmd-ruleset.xml
git commit -m "fix: update PMD ruleset to be compatible with PMD 7.0.0"
```
