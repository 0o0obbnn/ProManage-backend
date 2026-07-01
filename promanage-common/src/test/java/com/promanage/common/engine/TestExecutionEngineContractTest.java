package com.promanage.common.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TestExecutionEngine SPI 契约测试（M1-10 / ADR0008）。
 * <p>
 * 纯单元测试（无 Spring 上下文）：通过反射断言接口方法与契约字段存在，
 * 并以桩实现验证 execute / supports / engineType 的端到端契约。
 * </p>
 *
 * <p>目的：守护 SPI 形状与 DDL V2.0.18 前瞻列（engine_type / result_json / artifact_ref）对齐，
 * 防止后续重构无意破坏引擎接入契约。</p>
 */
class TestExecutionEngineContractTest {

    /** ExecutionResult 必须具备的字段（对齐 tb_test_execution V2.0.18 列）。 */
    private static final Set<String> REQUIRED_RESULT_FIELDS = Set.of(
            "status", "engineType", "resultJson", "artifactRef");

    /** ExecutionRequest 必须具备的字段（ADR0008 契约）。 */
    private static final Set<String> REQUIRED_REQUEST_FIELDS = Set.of(
            "testCaseId", "engineType", "environment", "params", "callbackUrl");

    // ------------------------------------------------------------------
    // 接口形状（反射）
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("TestExecutionEngine 接口形状")
    class InterfaceShapeTest {

        @Test
        @DisplayName("接口存在且为接口类型")
        void interfaceShouldExist() {
            Class<?> clazz = TestExecutionEngine.class;
            assertNotNull(clazz, "TestExecutionEngine 必须存在");
            assertTrue(clazz.isInterface(), "TestExecutionEngine 必须是接口");
        }

        @Test
        @DisplayName("engineType() 无参返回 String")
        void shouldDeclareEngineType() {
            Method m = assertDoesNotThrow(() ->
                    TestExecutionEngine.class.getMethod("engineType"));
            assertEquals(String.class, m.getReturnType(), "engineType() 应返回 String");
        }

        @Test
        @DisplayName("supports(String) 返回 boolean")
        void shouldDeclareSupports() {
            Method m = assertDoesNotThrow(() ->
                    TestExecutionEngine.class.getMethod("supports", String.class));
            assertEquals(boolean.class, m.getReturnType(), "supports 应返回基本类型 boolean");
        }

        @Test
        @DisplayName("execute(ExecutionRequest) 返回 ExecutionResult")
        void shouldDeclareExecute() {
            Method m = assertDoesNotThrow(() ->
                    TestExecutionEngine.class.getMethod("execute", ExecutionRequest.class));
            assertEquals(ExecutionResult.class, m.getReturnType(),
                    "execute 应返回 ExecutionResult");
        }
    }

    // ------------------------------------------------------------------
    // 契约字段（反射）
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("契约字段（对齐 DDL V2.0.18 / ADR0008）")
    class ContractFieldsTest {

        @Test
        @DisplayName("ExecutionResult 具备 status/engineType/resultJson/artifactRef 字段")
        void executionResultShouldExposeRequiredFields() {
            Class<?> clazz = ExecutionResult.class;
            for (String name : REQUIRED_RESULT_FIELDS) {
                Field f = assertDoesNotThrow(() -> clazz.getDeclaredField(name),
                        () -> "ExecutionResult 缺少必填字段: " + name);
                assertNotNull(f, "ExecutionResult." + name + " 应存在");
            }
        }

        @Test
        @DisplayName("ExecutionRequest 具备 testCaseId/engineType/environment/params/callbackUrl 字段")
        void executionRequestShouldExposeRequiredFields() {
            Class<?> clazz = ExecutionRequest.class;
            for (String name : REQUIRED_REQUEST_FIELDS) {
                Field f = assertDoesNotThrow(() -> clazz.getDeclaredField(name),
                        () -> "ExecutionRequest 缺少必填字段: " + name);
                assertNotNull(f, "ExecutionRequest." + name + " 应存在");
            }
        }

        @Test
        @DisplayName("ExecutionResult 实现 Serializable（便于跨服务/作业传输）")
        void executionResultShouldBeSerializable() {
            assertTrue(java.io.Serializable.class.isAssignableFrom(ExecutionResult.class),
                    "ExecutionResult 应实现 Serializable");
            assertTrue(java.io.Serializable.class.isAssignableFrom(ExecutionRequest.class),
                    "ExecutionRequest 应实现 Serializable");
        }
    }

    // ------------------------------------------------------------------
    // 端到端契约（桩实现，验证 SPI 可被实现并往返）
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("SPI 端到端（桩实现）")
    class StubImplementationTest {

        /** 最小桩：MANUAL 引擎，直接回填 PASS 结果。 */
        static final class ManualEngineStub implements TestExecutionEngine {
            @Override
            public String engineType() {
                return "MANUAL";
            }

            @Override
            public ExecutionResult execute(ExecutionRequest request) {
                return ExecutionResult.builder()
                        .status(ExecutionResult.STATUS_PASS)
                        .engineType(request.getEngineType())
                        .resultJson("{\"note\":\"manual\"}")
                        .artifactRef(null)
                        .durationMs(0L)
                        .build();
            }
        }

        @Test
        @DisplayName("supports 默认按 engineType 大小写不敏感匹配")
        void supportsShouldMatchEngineType() {
            TestExecutionEngine engine = new ManualEngineStub();
            assertTrue(engine.supports("MANUAL"), "supports 应匹配自身 engineType");
            assertTrue(engine.supports("manual"), "supports 应大小写不敏感");
            assertFalse(engine.supports("API"), "supports 不应匹配其它类型");
            assertFalse(engine.supports(null), "supports(null) 应返回 false");
        }

        @Test
        @DisplayName("execute 往返：请求字段 → 结果字段对齐可持久化列")
        void executeShouldReturnPersistableResult() {
            TestExecutionEngine engine = new ManualEngineStub();
            ExecutionRequest request = ExecutionRequest.builder()
                    .testCaseId(1001L)
                    .engineType("MANUAL")
                    .environment("staging")
                    .params(Map.of("tag", "smoke"))
                    .callbackUrl("https://host/api/jobs/1/callback")
                    .build();

            ExecutionResult result = engine.execute(request);

            assertNotNull(result);
            assertEquals(ExecutionResult.STATUS_PASS, result.getStatus());
            assertEquals("MANUAL", result.getEngineType(), "engineType 应对齐 V2.0.18 列");
            assertNotNull(result.getResultJson(), "resultJson 应可持久化到 V2.0.18 列");
            assertNull(result.getArtifactRef(), "artifactRef 可为空（无产物）");
            assertNull(result.getErrorMessage(), "成功时 errorMessage 应为空");
        }
    }
}
