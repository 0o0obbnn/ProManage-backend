package com.promanage.api.exception;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.exception.ProblemDetailFactory;
import com.promanage.common.util.IpUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 全局异常处理器（ADR 0004 / RFC 9457）
 * <p>
 * 统一处理应用中的各种异常，返回标准化 {@code application/problem+json}
 * 响应体（{@link ProblemDetail}）+ 正确 HTTP 状态码。
 * </p>
 * <p>
 * 成功响应仍走 {@code Result<T>}（由 ApiResponseWrapper 包装），本处理器只负责错误路径。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private String requestSummary(final HttpServletRequest request) {
        final String clientIp = request != null ? IpUtils.getClientIpAddress(request) : "unknown";
        final String userAgent = request != null ? request.getHeader("User-Agent") : "unknown";
        final String requestUrl = request != null ? request.getRequestURL().toString() : "unknown";
        final String method = request != null ? request.getMethod() : "unknown";
        return String.format("url=%s, method=%s, ip=%s, userAgent=%s", requestUrl, method, clientIp, userAgent);
    }

    private void logClientException(final String label, final Exception e, final HttpServletRequest request) {
        log.warn("{}: {}, request={}", label, e.getMessage(), requestSummary(request));
        log.debug("{} detail: type={}, message={}, request={}",
                label, e.getClass().getName(), e.getMessage(), requestSummary(request));
    }

    // ============================== 业务异常 ==============================

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemDetail> handleBusinessException(final BusinessException e, final HttpServletRequest request) {
        logClientException("业务异常", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(e);
        // of(BusinessException) 内部已按 code 推断 HttpStatus，这里对齐响应状态
        HttpStatus status = HttpStatus.resolve(problem.getStatus());
        if (status == null) {
            status = HttpStatus.BAD_REQUEST;
        }
        return ResponseEntity.status(status).body(problem);
    }

    // ============================== 参数校验异常 ==============================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValidException(final MethodArgumentNotValidException e,
                                                                               final HttpServletRequest request) {
        logClientException("参数验证异常", e, request);
        final List<Map<String, String>> errors = toFieldErrors(e.getBindingResult().getAllErrors().stream()
                .map(err -> err instanceof FieldError fe ? fe : new FieldError(err.getObjectName(),
                        err.getObjectName(), err.getDefaultMessage()))
                .toList());
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PARAM_ERROR, "参数验证失败", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ProblemDetail> handleBindException(final BindException e, final HttpServletRequest request) {
        logClientException("参数绑定异常", e, request);
        final List<Map<String, String>> errors = toFieldErrors(e.getBindingResult().getAllErrors().stream()
                .map(err -> err instanceof FieldError fe ? fe : new FieldError(err.getObjectName(),
                        err.getObjectName(), err.getDefaultMessage()))
                .toList());
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PARAM_ERROR, "参数绑定失败", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolationException(final ConstraintViolationException e,
                                                                           final HttpServletRequest request) {
        logClientException("约束违反异常", e, request);
        final List<Map<String, String>> errors = new ArrayList<>();
        final Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
        for (final ConstraintViolation<?> violation : violations) {
            final Map<String, String> error = new HashMap<>();
            error.put("field", violation.getPropertyPath().toString());
            error.put("message", violation.getMessage());
            errors.add(error);
        }
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.PARAM_ERROR, "参数约束验证失败", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentTypeMismatchException(final MethodArgumentTypeMismatchException e,
                                                                                  final HttpServletRequest request) {
        final String message = String.format("参数类型错误: %s 应为 %s 类型",
                e.getName(),
                e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知");
        log.warn("参数类型错误: {}, request={}", message, requestSummary(request));
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.BAD_REQUEST, message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgumentException(final IllegalArgumentException e, final HttpServletRequest request) {
        logClientException("非法参数", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.BAD_REQUEST, e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    // ============================== 认证/权限异常 ==============================

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(final AccessDeniedException e, final HttpServletRequest request) {
        logClientException("访问拒绝", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.FORBIDDEN, e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationCredentialsNotFoundException(
            final AuthenticationCredentialsNotFoundException e, final HttpServletRequest request) {
        logClientException("未认证访问", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.UNAUTHORIZED, e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentialsException(final BadCredentialsException e, final HttpServletRequest request) {
        logClientException("认证失败", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.INVALID_CREDENTIALS, e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    // ============================== 路由/未知异常 ==============================

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoHandlerFoundException(final NoHandlerFoundException e, final HttpServletRequest request) {
        logClientException("接口不存在", e, request);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.NOT_FOUND, e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleException(final Exception e, final HttpServletRequest request) {
        log.error("系统异常: {}, request={}", e.getMessage(), requestSummary(request), e);
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.INTERNAL_SERVER_ERROR, "服务器内部错误");
        // 严禁泄露堆栈；ProblemDetail 默认不含堆栈，这里显式保证 detail 不暴露内部细节
        problem.setDetail("服务器内部错误");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    // ============================== 工具方法 ==============================

    /**
     * 将 Spring 校验错误转为 {field, message} 列表（对齐 errors[] 契约）。
     */
    private List<Map<String, String>> toFieldErrors(final List<FieldError> fieldErrors) {
        final List<Map<String, String>> errors = new ArrayList<>();
        for (final FieldError error : fieldErrors) {
            final Map<String, String> entry = new HashMap<>();
            entry.put("field", error.getField());
            entry.put("message", error.getDefaultMessage());
            errors.add(entry);
        }
        return errors;
    }
}
