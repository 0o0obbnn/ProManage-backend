#!/usr/bin/env bash
# G7 反作弊 grep 门禁脚本（CI 用）
# 文档：docs/current/07-standards/CI门禁规格.md G7
# 受保护文件（R4 门禁配置保护）：改动须单独 PR + 人工批准
#
# 门禁生命周期（分阶段启用）：
#   - @Disabled/@Ignore + 空 catch：M0 起阻断（当前零命中，安全活化）
#   - mock/prepopulate/hardcode：M1-07/08（BugController 去 mock）后阻断，当前仅警告

set -euo pipefail
FAIL=0

echo "=== G7 反作弊 grep 门禁 ==="

# --- 硬阻断项（当前零命中，安全活化） ---

# 1. 禁止跳过测试（@Disabled / @Ignore）
echo "检查 @Disabled / @Ignore ..."
if grep -rnE "@Disabled|@Ignore" \
   promanage-backend/*/src/test \
   --include="*.java" 2>/dev/null; then
  echo "❌ FAIL: 发现被禁用的测试（@Disabled/@Ignore）"
  FAIL=1
fi

# 2. 禁止空 catch 吞异常
echo "检查空 catch ..."
if grep -rnzoE "catch *\([^)]*\) *\{\s*\}" \
   promanage-backend/*/src/main/java \
   --include="*.java" 2>/dev/null | tr '\0' '\n' | grep -q "catch"; then
  echo "❌ FAIL: 发现空 catch 吞异常"
  FAIL=1
fi

# --- 非阻断警告项（M1-07/08 后转阻断） ---

# 3. mock/硬编码残留（当前 BugController 有已知 mock，M1-07/08 清理后转阻断）
echo "检查 mock/硬编码残留（当前仅警告，M1-07/08 后转阻断）..."
MOCK_COUNT=$(grep -rniE "prepopulate|mock data|// *TODO.*impl|hardcod" \
   promanage-backend/*/src/main/java \
   --include="*.java" 2>/dev/null | wc -l | tr -d ' ')
if [ "$MOCK_COUNT" -gt 0 ]; then
  echo "⚠️  WARN: 发现 $MOCK_COUNT 处 mock/硬编码残留（M1-07/08 清理后将转阻断）"
  # 当前不 fail；M1-07/08 完成后取消下行注释转阻断
  # FAIL=1
fi

# --- 汇总 ---
if [ "$FAIL" -eq 1 ]; then
  echo "❌ G7 门禁失败"
  exit 1
else
  echo "✅ G7 门禁通过"
  exit 0
fi
