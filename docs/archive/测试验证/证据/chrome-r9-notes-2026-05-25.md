---
kind: 参考
status: 已废弃
updated: 2026-05-25
---

# Chrome 联调证据快照（R9，2026-05-25 10:34 CST）

## 工具状态
- 工具：`@chrome` (`mcp__chrome_devtools__`)
- 可见页面：
  - `chrome-error://chromewebdata/`
  - `https://example.com/`
- 当前选中页：`chrome-error://chromewebdata/`

## 网络抓取结果
- `GET http://192.168.4.167:3000/login` -> `net::ERR_CONNECTION_REFUSED`

## 结论
- 本轮 `@chrome` 会话未附着到本地业务页（`http://localhost:3000`），因此无法直接产出本轮业务页面的网络明细。
- 本轮功能联调主证据改由 Playwright 全路由冒烟与 API 烟测提供，见：
  - `docs/testing/evidence/ui-route-smoke-r8-2026-05-25.json`
  - `docs/testing/evidence/api-smoke-r7-2026-05-25.txt`
