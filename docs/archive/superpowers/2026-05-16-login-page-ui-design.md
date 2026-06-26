---
kind: 参考
status: 已废弃
updated: 2026-05-16
---

# ProManage 登录页面 UI 设计规范

## 1. 背景与目标
为 ProManage 智能项目管理系统设计一个符合“智能化、现代化”愿景的登录页面原型。该页面需体现系统的高级感，同时保证良好的用户体验和研发协作氛围。

## 2. 设计风格：智能化玻璃拟态 (Intelligent Glassmorphism)
- **核心理念**：通过通透的质感、动态的色彩和细腻的微交互，传达“智能”与“高效”的品牌形象。
- **视觉特征**：
  - **背景**：深色系动态弥散渐变（Mesh Gradient）。基色为 `#0f172a`（深蓝）和 `#1e1b4b`（深紫），点缀 `#3b82f6`（品牌蓝）和 `#8b5cf6`（品牌紫）的模糊光晕。
  - **玻璃卡片**：中央登录区域采用毛玻璃效果。
    - `background: rgba(255, 255, 255, 0.05)`
    - `backdrop-filter: blur(20px)`
    - `border: 1px solid rgba(255, 255, 255, 0.1)`
    - `border-radius: 16px`
  - **字体**：标题使用 `Plus Jakarta Sans`，正文使用系统默认字体。

## 3. 功能布局 (Standard Layout)
- **主体区域**：
  - 系统 Logo 与名称 (ProManage)
  - 欢迎语 (Welcome back)
  - 账号输入框 (Email / Username)
  - 密码输入框 (Password)
  - 登录按钮 (Primary Action)
  - 辅助操作：记住我 (Checkbox)、忘记密码 (Link)
- **底部区域**：
  - 第三方登录：GitHub、GitLab 图标按钮
  - 注册入口：没有账号？立即注册 (Link)

## 4. 技术栈
- **框架**：Vue 3 (Composition API)
- **组件库**：Ant Design Vue 5.x (用于基础逻辑)
- **样式**：Vanilla CSS / Tailwind CSS (用于自定义玻璃效果)
- **图标**：Lucide Icons

## 5. 交互逻辑
- **入场动画**：登录卡片向上平滑位移并淡入 (100ms offset, 600ms duration)。
- **焦点状态**：输入框获取焦点时，边框颜色变为蓝色并带有微弱的外发光。
- **加载反馈**：登录中按钮显示 Loading 状态。

## 6. 验收标准
- 符合 UI 组件规范中的色彩和间距系统。
- 响应式适配：在移动端 (375px+) 保持良好的可操作性。
- 符合 WCAG 2.1 基础对比度要求（虽然是深色主题，需保证文字清晰度）。
