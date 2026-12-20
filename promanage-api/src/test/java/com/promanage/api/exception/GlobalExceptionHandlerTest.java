package com.promanage.api.exception;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * GlobalExceptionHandler 单元测试（M0-04）
 * <p>
 * 直接调用 handler 方法断言返回的 {@code ResponseEntity<ProblemDetail>}：
 * HTTP 状态码 / body 字段（type/status/code/detail/errors/traceId）。
 * content-type=application/problem+json 由 Spring 框架对 ProblemDetail 默认设置，
 * 在此校验 ProblemDetail 内容即可。
 * </p>
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("验收点1: 校验失败 → 400 + errors[] 含 field/message")
    void validationFailureShouldReturn400WithErrors() throws NoSuchMethodException {
        // 构造一个带 field 错误的 MethodArgumentNotValidException（需合法 MethodParameter）
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "dto");
        bindingResult.addError(new FieldError("dto", "name", "名称不能为空"));
        java.lang.reflect.Method method = ValidationTarget.class.getDeclaredMethod("dummy", Object.class);
        org.springframework.core.MethodParameter parameter = new org.springframework.core.MethodParameter(method, 0);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ProblemDetail> response = handler.handleMethodArgumentNotValidException(ex, null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().getStatus());
        Object errors = response.getBody().getProperties().get("errors");
        assertNotNull(errors, "errors[] 必须存在");
        @SuppressWarnings("unchecked")
        java.util.List<Map<String, String>> errorList = (java.util.List<Map<String, String>>) errors;
        assertEquals("name", errorList.get(0).get("field"));
        assertEquals("名称不能为空", errorList.get(0).get("message"));
        // type 应指向 PARAM_ERROR
        assertTrue(response.getBody().getType().toString().endsWith("/PARAM_ERROR"));
    }

    @Test
    @DisplayName("验收点2: 业务异常 PROJECT_NOT_FOUND → 404 + 正确 type + code")
    void businessExceptionShouldReturnMappedStatusAndType() {
        BusinessException ex = new BusinessException(ResultCode.PROJECT_NOT_FOUND, "项目 99 不存在");

        ResponseEntity<ProblemDetail> response = handler.handleBusinessException(ex, null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(404, response.getBody().getStatus());
        assertEquals("https://promanage/errors/PROJECT_NOT_FOUND", response.getBody().getType().toString());
        assertEquals(4001, response.getBody().getProperties().get("code"));
        assertEquals("项目 99 不存在", response.getBody().getDetail());
    }

    @Test
    @DisplayName("验收点3: 未知异常 → 500 + traceId + 无堆栈泄露")
    void unknownExceptionShouldReturn500WithTraceIdNoStack() {
        IllegalStateException ex = new IllegalStateException("DB connection lost: jdbc://internal-host:5432/db");

        ResponseEntity<ProblemDetail> response = handler.handleException(ex, null);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(500, response.getBody().getStatus());
        assertNotNull(response.getBody().getProperties().get("traceId"), "500 必须含 traceId");
        // detail 不得泄露内部细节
        assertEquals("服务器内部错误", response.getBody().getDetail());
        // 响应体所有 property 值都不应包含内部连接串/堆栈
        response.getBody().getProperties().forEach((k, v) -> {
            assertFalse(v.toString().contains("jdbc://internal-host"),
                    "响应泄露内部细节 [" + k + "]: " + v);
            assertFalse(v.toString().contains("DB connection lost"),
                    "响应泄露异常消息 [" + k + "]: " + v);
        });
    }

    @Test
    @DisplayName("AccessDeniedException → 403")
    void accessDeniedShouldReturn403() {
        ResponseEntity<ProblemDetail> response = handler.handleAccessDeniedException(
                new org.springframework.security.access.AccessDeniedException("denied"), null);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(response.getBody().getType().toString().endsWith("/FORBIDDEN"));
    }

    @Test
    @DisplayName("BadCredentialsException → 401 + INVALID_CREDENTIALS type")
    void badCredentialsShouldReturn401() {
        ResponseEntity<ProblemDetail> response = handler.handleBadCredentialsException(
                new org.springframework.security.authentication.BadCredentialsException("坏凭证"), null);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("https://promanage/errors/INVALID_CREDENTIALS", response.getBody().getType().toString());
    }

    /** 用于构造合法 MethodParameter 的辅助类 */
    @SuppressWarnings("unused")
    static class ValidationTarget {
        void dummy(Object arg) {
        }
    }
}
