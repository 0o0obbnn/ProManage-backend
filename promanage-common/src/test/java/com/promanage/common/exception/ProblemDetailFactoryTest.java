package com.promanage.common.exception;

import com.promanage.common.domain.ResultCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ProblemDetailFactory 专项单测（M0-04）
 * <p>
 * 验证 ResultCode → ProblemDetail 的契约映射（type/title/status/code/traceId/errors）。
 * </p>
 */
class ProblemDetailFactoryTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Nested
    @DisplayName("ResultCode → HTTP 状态映射")
    class HttpStatusMappingTest {

        @Test
        @DisplayName("code 本身是 HTTP 状态码时直接使用（NOT_FOUND→404）")
        void resultCodeThatIsHttpStatusShouldMapDirectly() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NOT_FOUND, null);
            assertEquals(HttpStatus.NOT_FOUND.value(), problem.getStatus());
        }

        @Test
        @DisplayName("业务码 DATA_NOT_FOUND(1002) 应映射到 404")
        void dataNotFoundShouldMapTo404() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.DATA_NOT_FOUND, "找不到记录");
            assertEquals(404, problem.getStatus());
        }

        @Test
        @DisplayName("业务码 DATA_ALREADY_EXISTS(1003) 应映射到 409")
        void dataAlreadyExistsShouldMapTo409() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.DATA_ALREADY_EXISTS, "已存在");
            assertEquals(409, problem.getStatus());
        }

        @Test
        @DisplayName("业务码 INVALID_CREDENTIALS(2002) 应映射到 401")
        void invalidCredentialsShouldMapTo401() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.INVALID_CREDENTIALS, null);
            assertEquals(401, problem.getStatus());
        }

        @Test
        @DisplayName("业务码 NO_PERMISSION(5001) 应映射到 403")
        void noPermissionShouldMapTo403() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NO_PERMISSION, null);
            assertEquals(403, problem.getStatus());
        }

        @Test
        @DisplayName("业务码 PROJECT_NOT_FOUND(4001) 应映射到 404")
        void projectNotFoundShouldMapTo404() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PROJECT_NOT_FOUND, null);
            assertEquals(404, problem.getStatus());
        }

        @Test
        @DisplayName("业务码 PROJECT_NAME_EXISTS(4002) 应映射到 409")
        void projectNameExistsShouldMapTo409() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PROJECT_NAME_EXISTS, null);
            assertEquals(409, problem.getStatus());
        }
    }

    @Nested
    @DisplayName("ProblemDetail 字段契约")
    class FieldContractTest {

        @Test
        @DisplayName("type URI 应为 https://promanage/errors/{ResultCode.name()}")
        void typeUriShouldUseResultCodeName() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PROJECT_NAME_EXISTS, null);
            assertNotNull(problem.getType());
            assertEquals("https://promanage/errors/PROJECT_NAME_EXISTS", problem.getType().toString());
        }

        @Test
        @DisplayName("title 应等于 ResultCode.message")
        void titleShouldBeResultCodeMessage() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NOT_FOUND, null);
            assertEquals(ResultCode.NOT_FOUND.getMessage(), problem.getTitle());
        }

        @Test
        @DisplayName("扩展 code 应等于 ResultCode.getCode()")
        void codeExtensionShouldBeResultCodeInt() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PROJECT_NAME_EXISTS, null);
            assertEquals(4002, problem.getProperties().get("code"));
        }

        @Test
        @DisplayName("detail 为空时回退到 ResultCode.message")
        void emptyDetailShouldFallbackToMessage() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NOT_FOUND, null);
            assertEquals(ResultCode.NOT_FOUND.getMessage(), problem.getDetail());
        }

        @Test
        @DisplayName("detail 非空时应使用传入的 detail")
        void providedDetailShouldBeUsed() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NOT_FOUND, "项目 42 不存在");
            assertEquals("项目 42 不存在", problem.getDetail());
        }

        @Test
        @DisplayName("traceId 扩展字段应存在且非空")
        void traceIdShouldBePresent() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.INTERNAL_SERVER_ERROR, null);
            Object traceId = problem.getProperties().get("traceId");
            assertNotNull(traceId, "traceId 扩展字段必须存在");
            assertFalse(((String) traceId).isBlank(), "traceId 不能为空");
        }
    }

    @Nested
    @DisplayName("errors[] 校验错误列表")
    class ErrorsListTest {

        @Test
        @DisplayName("传入 errors[] 时应作为扩展字段输出")
        void errorsShouldBeExposedAsExtension() {
            List<Map<String, String>> errors = List.of(
                    Map.of("field", "name", "message", "不能为空"),
                    Map.of("field", "age", "message", "必须为正数")
            );
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PARAM_ERROR, "校验失败", errors);
            Object errorsProp = problem.getProperties().get("errors");
            assertNotNull(errorsProp);
            assertTrue(errorsProp instanceof List, "errors 应为 List");
            assertEquals(2, ((List<?>) errorsProp).size());
        }

        @Test
        @DisplayName("不传 errors 或传空列表时，errors 扩展字段应不存在")
        void noErrorsShouldOmitExtension() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PARAM_ERROR, null);
            assertNull(problem.getProperties().get("errors"), "无校验错误时不应出现 errors 字段");
        }
    }

    @Nested
    @DisplayName("BusinessException 转换")
    class BusinessExceptionTest {

        @Test
        @DisplayName("可匹配 ResultCode 的业务异常应按映射表返回状态")
        void businessExceptionWithMatchingResultCode() {
            BusinessException ex = new BusinessException(ResultCode.PROJECT_NOT_FOUND, "项目 99 不存在");
            ProblemDetail problem = ProblemDetailFactory.of(ex);
            assertEquals(404, problem.getStatus());
            assertEquals("https://promanage/errors/PROJECT_NOT_FOUND", problem.getType().toString());
            assertEquals(4001, problem.getProperties().get("code"));
            assertEquals("项目 99 不存在", problem.getDetail());
        }

        @Test
        @DisplayName("不可匹配 ResultCode 的裸 code 业务异常应回退到 400")
        void businessExceptionWithBareCodeShouldFallbackTo400() {
            BusinessException ex = new BusinessException(9999, "自定义业务错误");
            ProblemDetail problem = ProblemDetailFactory.of(ex);
            assertEquals(400, problem.getStatus());
            assertEquals(9999, problem.getProperties().get("code"));
        }
    }

    @Nested
    @DisplayName("无堆栈泄露")
    class NoStackLeakTest {

        @Test
        @DisplayName("500 响应不应在 properties 中暴露堆栈")
        void serverErrorShouldNotExposeStacktrace() {
            ProblemDetail problem = ProblemDetailFactory.of(ResultCode.INTERNAL_SERVER_ERROR, null);
            // ProblemDetail 不含堆栈字段；断言所有 property key 不含 stacktrace/cause
            for (String key : problem.getProperties().keySet()) {
                assertFalse(key.toLowerCase().contains("stack") || key.toLowerCase().contains("cause"),
                        "500 响应不应包含堆栈相关字段: " + key);
            }
        }
    }
}
