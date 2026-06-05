---
kind: 工作
status: 待办
updated: 2026-05-26
---

# ProManage Next Version Development Tasks: AI Agent Project Management Platform

**Version target**: Next major functional version
**Created**: 2026-05-17
**Scope**: Product, frontend, backend, data model, AI Agent capability, and integration planning
**Status**: Planning baseline

## 1. Product Positioning

ProManage should evolve from a project/task/document management tool into an **AI Agent-driven R&D project management and delivery decision platform**.

Traditional project management flow remains the operational backbone:

```text
Project -> Requirement -> Task -> Test -> Defect -> Release -> Retrospective
```

AI Agent capability should change how the flow runs:

```text
Sense -> Analyze -> Predict -> Recommend -> Automate -> Learn
```

The next version must therefore add missing product modules and embed AI into real business workflows, not only provide a chat box.

## 2. Module Placement Strategy

### 2.1 New First-Level Modules

These modules have independent objects, workflows, permissions, reports, and cross-module relationships. They should be added as first-level product modules.

| Module | Reason | Main users |
|---|---|---|
| Product Management | Product lines, roadmap, versions, feedback, and product decisions are not project-detail subfeatures. | Product manager, project manager, leadership |
| Requirement Management | Requirements are the upstream source of design, task, test, defect, release, and feedback traceability. | Product manager, project manager, development lead, QA |
| Collaboration Space | Discussions, meetings, decisions, and action items need an independent collaboration surface to avoid scattered communication. | All project members |
| Release / DevOps | Repository, CI/CD, environments, release approval, rollback, and quality gates are delivery-platform capabilities. | Developer, QA, DevOps, project manager |
| Analytics and Decision Reports | Cross-project progress, quality, cost, capacity, and delivery reports support management decisions. | Project manager, department lead, leadership |
| AI Agent Hub | Agent configuration, execution records, tool calls, approvals, and knowledge retrieval need a controlled central hub. | Admin, project manager, specialist roles |

### 2.2 Existing Modules to Enhance

These capabilities belong inside existing modules because they extend current objects and flows.

| Existing module | Enhancements |
|---|---|
| Workspace / Project Cockpit | Today's priorities, risks, blockers, overdue items, meeting reminders, AI daily brief, health score, critical path, team load |
| Project Management | Milestones, phases, WBS, project cost, risk register, retrospective, archival workflow |
| Iteration / Task Management | Sprint management, Epic/Story/Task/Sub-task hierarchy, estimation, dependency visualization, blocker workflow |
| Test Management | Test plan, test task, execution plan, quality gate, coverage, defect trend, requirement-test-defect matrix |
| Defect / Issue Management | Independent bug lifecycle, root cause, escape analysis, verification flow, separate Incident handling |
| Document / Knowledge Base | PRD, technical design, API docs, DB design, test docs, meeting notes, release notes, retrospectives, FAQ, knowledge graph |
| System Management | User, role, organization, menu permission, data permission, approval workflow config, dictionary config, notification config, model config, Agent config, MCP tool config, audit log, tenant management |

## 3. Target Product Menu

```text
Workspace
Project Management
Product Management
Requirement Management
Iteration / Task Management
Test Management
Defect / Incident Management
Document / Knowledge Base
Collaboration Space
Release / DevOps
Analytics and Reports
AI Agent Hub
System Management
```

## 4. Development Tasks by Module

### 4.1 Workspace / Project Cockpit Enhancement

**Goal**: Make the homepage actively answer "what matters today, where is the risk, and what should be handled first".

- [ ] Add cockpit data model or aggregation DTOs for today's focus items.
- [ ] Add overdue item aggregation across tasks, tests, defects, approvals, and releases.
- [ ] Add blocker aggregation and blocker duration tracking.
- [ ] Add project risk warning aggregation.
- [ ] Add project health score calculation.
- [ ] Add critical path progress summary.
- [ ] Add team load summary by member and project.
- [ ] Add meeting reminder and action item summary.
- [ ] Add AI daily project brief endpoint.
- [ ] Add frontend cockpit sections for priorities, risk, blockers, overdue items, health, critical path, and team load.

**AI enablement**:

- [ ] PM Agent summarizes daily priorities and recommends handling order.
- [ ] Risk Agent explains why a project is unhealthy and suggests mitigation actions.

### 4.2 Product Management

**Goal**: Add product-side planning and decision context before requirements become execution work.

- [ ] Add product line model.
- [ ] Add product version planning model.
- [ ] Add roadmap model and timeline view.
- [ ] Add feature list model.
- [ ] Add user feedback model.
- [ ] Add competitor analysis document type or product artifact type.
- [ ] Add product decision record model.
- [ ] Add product metrics model.
- [ ] Add product release plan model.
- [ ] Add frontend first-level Product Management route and pages.

**AI enablement**:

- [ ] Product Agent clusters feedback into candidate features.
- [ ] Product Agent drafts roadmap options based on priority, risk, and available capacity.

### 4.3 Requirement Management

**Goal**: Build the complete traceability chain from requirement to design, task, test, defect, release, and feedback.

- [ ] Add requirement pool model.
- [ ] Add PRD entity or structured PRD metadata linked to documents.
- [ ] Add requirement review workflow.
- [ ] Add requirement priority and scoring fields.
- [ ] Add requirement version model.
- [ ] Add requirement change workflow.
- [ ] Add user story model.
- [ ] Add acceptance criteria model.
- [ ] Add requirement traceability matrix.
- [ ] Add links from requirement to design docs, tasks, test cases, defects, releases, and feedback.
- [ ] Add frontend first-level Requirement Management route and pages.

**AI enablement**:

- [ ] Product Agent transforms requirement drafts into user stories.
- [ ] PM Agent recommends task breakdown from approved requirements.
- [ ] Test Agent generates candidate test cases from acceptance criteria.
- [ ] Knowledge Agent retrieves related historical requirements and decisions.

### 4.4 Project Management Enhancement

**Goal**: Cover the full project lifecycle from initiation to delivery and retrospective.

- [ ] Add project initiation workflow.
- [ ] Add milestone model.
- [ ] Add project phase model.
- [ ] Add WBS model or WBS view backed by task hierarchy.
- [ ] Add project cost fields and cost tracking.
- [ ] Add project risk register.
- [ ] Add project retrospective model.
- [ ] Add project archive workflow and archive evidence.
- [ ] Add frontend tabs or subpages for milestones, phases, WBS, cost, risks, retrospective, and archive.

**AI enablement**:

- [ ] PM Agent identifies milestone slippage risk.
- [ ] Risk Agent correlates blockers, workload, and defect density with delivery risk.

### 4.5 Iteration / Task Management Enhancement

**Goal**: Make task management support real agile execution.

- [ ] Add backend Sprint model and CRUD APIs.
- [ ] Add Epic and Story support, either as task types with hierarchy or dedicated entities.
- [ ] Add task dependency graph endpoint.
- [ ] Add blocker reason and unblock workflow.
- [ ] Add overdue reminder rules.
- [ ] Add task attachment persistence and preview integration.
- [ ] Add task worklog and estimate-vs-actual reports.
- [ ] Connect frontend Sprint selector and Sprint API to backend.
- [ ] Add frontend Epic/Story/Task/Sub-task hierarchy view.

**AI enablement**:

- [ ] Developer Agent recommends task split and dependency order.
- [ ] PM Agent flags unrealistic estimates and overloaded assignees.

### 4.6 Test Management Enhancement

**Goal**: Make testing a differentiating capability, not only test case CRUD.

- [ ] Add test plan model.
- [ ] Add test task model.
- [ ] Add test execution plan and run model.
- [ ] Add automated test integration model.
- [ ] Add interface test integration model.
- [ ] Add performance test integration model.
- [ ] Add quality gate model.
- [ ] Add coverage report model.
- [ ] Add defect trend analysis.
- [ ] Add requirement-test-defect traceability matrix.
- [ ] Add frontend pages for test plans, test runs, quality gates, and coverage.

**AI enablement**:

- [ ] Test Agent generates test cases from requirements and acceptance criteria.
- [ ] Test Agent identifies high-risk test gaps.
- [ ] Test Agent summarizes failed executions and likely root causes.

### 4.7 Defect / Incident Management

**Goal**: Separate development/test defects from production incidents while sharing issue handling primitives where useful.

- [ ] Add Bug entity and lifecycle independent from task type.
- [ ] Add bug severity, priority, reproduction steps, environment, affected version, assignee, reporter, and verifier fields.
- [ ] Add bug links to requirement, task, test case, release, and version.
- [ ] Add root cause analysis field and workflow.
- [ ] Add escape analysis field and report.
- [ ] Add fix verification workflow.
- [ ] Add Incident entity for production issues.
- [ ] Add incident severity, timeline, mitigation, rollback, postmortem, and customer impact fields.
- [ ] Add frontend Defect / Incident first-level or grouped module pages.

**AI enablement**:

- [ ] Developer Agent recommends likely impacted code areas from bug description.
- [ ] Risk Agent predicts incident risk from release, defect, and CI/CD signals.
- [ ] Knowledge Agent retrieves similar bugs and previous fixes.

### 4.8 Document / Knowledge Base Enhancement

**Goal**: Turn documents into structured project knowledge and Agent context.

- [ ] Add document type taxonomy for PRD, technical design, API, database, test, meeting note, operation manual, release note, retrospective, FAQ.
- [ ] Add knowledge graph relation types across requirements, documents, tasks, tests, defects, releases, and decisions.
- [ ] Add meeting note template and action item extraction target.
- [ ] Add release note template and link to release records.
- [ ] Add retrospective template and link to project archive.
- [ ] Add document-to-Agent retrieval metadata.
- [ ] Add frontend knowledge graph or related-context panel.

**AI enablement**:

- [ ] Knowledge Agent answers questions with citations to project artifacts.
- [ ] Meeting Agent converts meeting notes into decisions, action items, and tasks.

### 4.9 Collaboration Space

**Goal**: Centralize communication that would otherwise scatter across chat, email, meetings, and documents.

- [ ] Add project discussion model.
- [ ] Add group collaboration spaces.
- [ ] Add @mention model and notification integration.
- [ ] Add meeting model.
- [ ] Add meeting minutes model.
- [ ] Add action item model linked to users and due dates.
- [ ] Add decision record model.
- [ ] Add file sharing surface linked to documents.
- [ ] Add frontend first-level Collaboration Space route and pages.

**AI enablement**:

- [ ] Meeting Agent summarizes meetings and extracts action items.
- [ ] PM Agent checks action item completion and escalates overdue items.

### 4.10 Release / DevOps

**Goal**: Connect project management to real engineering delivery.

- [ ] Add code repository integration model for GitHub, GitLab, and Gitee.
- [ ] Add CI/CD provider integration model.
- [ ] Add build record model.
- [ ] Add release plan model.
- [ ] Add release approval workflow.
- [ ] Add gray release record model.
- [ ] Add rollback record model.
- [ ] Add environment management model.
- [ ] Add change management linkage from release to change request.
- [ ] Add quality gate checks before release.
- [ ] Add release risk checklist.
- [ ] Add frontend first-level Release / DevOps route and pages.

**AI enablement**:

- [ ] DevOps Agent summarizes CI/CD failures and likely causes.
- [ ] DevOps Agent performs pre-release risk checks.
- [ ] Risk Agent recommends rollback or gray-release strategy when quality signals degrade.

### 4.11 Analytics and Decision Reports

**Goal**: Build decision-oriented reports rather than decorative dashboards.

- [ ] Add project progress report.
- [ ] Add requirement delivery report.
- [ ] Add iteration burndown report.
- [ ] Add team load report.
- [ ] Add defect trend report.
- [ ] Add test coverage report.
- [ ] Add work hour statistics.
- [ ] Add delivery efficiency metrics.
- [ ] Add project cost report.
- [ ] Add risk distribution report.
- [ ] Add version quality report.
- [ ] Add team performance analysis.
- [ ] Add frontend first-level Analytics and Reports route and pages.

**AI enablement**:

- [ ] PM Agent generates executive summaries from report data.
- [ ] Risk Agent explains abnormal metrics and recommends interventions.

### 4.12 AI Agent Hub

**Goal**: Make AI a controlled execution and decision layer embedded into business workflows.

- [ ] Add Agent definition model.
- [ ] Add Agent role model: PM, Product, Test, Developer, Architect, DevOps, Knowledge, Meeting, Risk.
- [ ] Add model provider configuration model.
- [ ] Add MCP tool configuration model.
- [ ] Add Agent skill/tool permission model.
- [ ] Add Agent execution record model.
- [ ] Add Agent approval request model.
- [ ] Add Agent audit log model.
- [ ] Add Agent memory/context source configuration.
- [ ] Add Agent task queue and status model.
- [ ] Add frontend first-level AI Agent Hub route and pages.

**AI enablement**:

- [ ] PM Agent tracks plans, progress, and risk.
- [ ] Product Agent analyzes requirements and optimizes PRDs.
- [ ] Test Agent generates tests and analyzes defects.
- [ ] Developer Agent suggests task breakdown and code impact.
- [ ] Architect Agent identifies architecture risks and technical debt.
- [ ] DevOps Agent analyzes release, environment, and CI/CD state.
- [ ] Knowledge Agent retrieves project context with citations.
- [ ] Meeting Agent creates minutes and action items.
- [ ] Risk Agent predicts delay, quality, resource, and scope risks.

### 4.13 System Management Enhancement

**Goal**: Add platform governance required by enterprise AI project management.

- [ ] Complete role and permission UI alignment with backend APIs.
- [ ] Add organization structure management UI.
- [ ] Add menu permission management.
- [ ] Add data permission configuration.
- [ ] Add approval workflow configuration.
- [ ] Add dictionary configuration.
- [ ] Add notification configuration.
- [ ] Add model configuration.
- [ ] Add Agent configuration.
- [ ] Add MCP tool configuration.
- [ ] Add audit log query and export.
- [ ] Add tenant management UI and backend hardening.

## 5. Cross-Module Traceability Requirements

The next version must support these traceability paths:

- [ ] Product feedback -> Product feature -> Requirement.
- [ ] Requirement -> PRD document -> Design document -> Task.
- [ ] Requirement -> Test case -> Test execution -> Defect.
- [ ] Defect -> Task -> Fix verification -> Release.
- [ ] Change request -> Impacted requirement/task/document/test/release.
- [ ] Release -> Build -> Quality gate -> Rollback or production incident.
- [ ] Meeting action item -> Task or decision record.
- [ ] AI recommendation -> Human approval -> Execution record -> Audit log.

## 6. Suggested Delivery Phases

### Phase 1: Requirement and Product Foundation

- [ ] Product Management backend model and basic APIs.
- [ ] Requirement Management backend model and basic APIs.
- [ ] Requirement traceability matrix foundation.
- [ ] Frontend first-level menus for Product and Requirement.
- [ ] AI-assisted requirement split prototype connected to real requirement records.

### Phase 2: Execution and Quality Closure

- [ ] Sprint backend model and APIs.
- [ ] Epic/Story/Task hierarchy.
- [ ] Test plan and test run models.
- [ ] Independent Bug lifecycle.
- [ ] Requirement-task-test-defect traceability.

### Phase 3: Delivery Platform

- [ ] Release / DevOps module foundation.
- [ ] Repository and CI/CD integration model.
- [ ] Release approval and quality gate.
- [ ] Incident management.
- [ ] Release risk checklist.

### Phase 4: Decision and AI Layer

- [ ] Analytics and Reports module.
- [ ] AI Agent Hub backend models.
- [ ] Agent execution records and approval audit.
- [ ] Workspace AI daily brief based on real cross-module data.
- [ ] Knowledge retrieval metadata and cited answers.

### Phase 5: Governance and Enterprise Readiness

- [ ] System management advanced configuration.
- [ ] Model and MCP tool configuration.
- [ ] Audit log and tenant management.
- [ ] Data permission hardening.
- [ ] Cross-module performance and security review.

## 7. Acceptance Criteria

- [ ] All new first-level modules have backend APIs, frontend routes, permissions, and documentation.
- [ ] Existing modules expose the enhanced subfeatures listed in this plan.
- [ ] AI Agent features operate on real business records, not only static mock data.
- [ ] Every AI-suggested action that changes project data creates an approval or audit record.
- [ ] Requirement-to-release traceability can be demonstrated on at least one complete sample project.
- [ ] Workspace can answer today's priorities, risks, blockers, overdue items, health, critical path, and team load.
- [ ] Reports provide decision support with explainable metrics and drill-down links.
- [ ] Documentation is updated in `docs/README.md`, API docs, and module guides after implementation.

## 8. Out of Scope for This Version

- Full autonomous code modification without human approval.
- Replacing existing project, task, document, test, and change modules.
- Production-grade integrations with every external provider. Start with one Git provider and one CI/CD provider.
- Complex machine-learning model training. Use rule-based and LLM-assisted workflows first, with auditable outputs.

## 9. Open Decisions

- [ ] Confirm whether Product Management and Requirement Management should share a single version model or separate product-version and requirement-version models.
- [ ] Confirm the first Git provider: GitHub, GitLab, or Gitee.
- [ ] Confirm the first CI/CD provider: GitHub Actions, GitLab CI, or Jenkins.
- [ ] Confirm whether Incident should be a separate first-level menu or grouped under Defect / Incident Management.
- [ ] Confirm the default AI provider and model routing policy.
- [ ] Confirm which Agent actions are allowed to execute automatically and which require approval.
