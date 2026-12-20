package com.promanage.common.exception;

import com.promanage.common.domain.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Problem Details 工厂（ADR 0004 / RFC 9457）
 * <p>
 * 将 {@link ResultCode} 与 {@link BusinessException} 转换为标准
 * {@code application/problem+json} 响应体（{@link ProblemDetail}）。
 * </p>
 * <p>
 * 字段契约（对齐 治理版API设计.md §三）：
 * <ul>
 *   <li>{@code type} —— 错误码 URI，形如 {@code https://promanage/errors/{ResultCode.name()}}</li>
 *   <li>{@code title} —— ResultCode.message</li>
 *   <li>{@code status} —— HTTP 状态码（按映射表）</li>
 *   <li>{@code detail} —— 具体描述（可选，来自异常/请求）</li>
 *   <li>{@code instance} —— 请求路径</li>
 *   <li>扩展 {@code code} —— ResultCode.getCode() 内部码</li>
 *   <li>扩展 {@code traceId} —— 链路追踪标识（用于 500 关联日志）</li>
 *   <li>扩展 {@code errors[]} —— 校验错误列表（field/message）</li>
 * </ul>
 *
 * @author ProManage Team
 */
@Slf4j
public final class ProblemDetailFactory {

    /** 错误码 URI 前缀 */
    private static final String TYPE_URI_PREFIX = "https://promanage/errors/";

    /** MDC 中 traceId 的键名 */
    private static final String MDC_TRACE_ID = "traceId";

    private ProblemDetailFactory() {
    }

    /**
     * 由 ResultCode 构建 ProblemDetail。
     *
     * @param resultCode 结果码（提供 code / message / name）
     * @param detail     具体描述（可为 null，回退到 resultCode.message）
     * @return ProblemDetail
     */
    public static ProblemDetail of(final ResultCode resultCode, final String detail) {
        return build(resultCode, detail, null);
    }

    /**
     * 由 ResultCode 构建 ProblemDetail，附带校验错误列表。
     *
     * @param resultCode 结果码
     * @param detail     具体描述
     * @param errors     校验错误列表（每项 {field, message}）
     * @return ProblemDetail
     */
    public static ProblemDetail of(final ResultCode resultCode, final String detail, final List<Map<String, String>> errors) {
        return build(resultCode, detail, errors);
    }

    /**
     * 由 BusinessException 构建 ProblemDetail。
     * <p>
     * 优先按 ResultCode 映射；若异常 code 不对应任何 ResultCode，则按 code 数值/映射表推断 HTTP 状态。
     * </p>
     *
     * @param ex 业务异常
     * @return ProblemDetail
     */
    public static ProblemDetail of(final BusinessException ex) {
        final ResultCode rc = resolveResultCode(ex.getCode());
        final String detail = ex.getMessage();
        if (rc != null) {
            return build(rc, detail, null);
        }
        // 异常 code 无法匹配到 ResultCode：用裸 code 构造，状态按 code 数值推断
        final HttpStatus status = resolveHttpStatusByCode(ex.getCode());
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail == null ? status.getReasonPhrase() : detail);
        problem.setType(URI.create(TYPE_URI_PREFIX + "B_" + ex.getCode()));
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", ex.getCode());
        applyContext(problem);
        return problem;
    }

    // ============================== 内部实现 ==============================

    private static ProblemDetail build(final ResultCode rc, final String detail, final List<Map<String, String>> errors) {
        final HttpStatus status = resolveHttpStatus(rc);
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                (detail == null || detail.isBlank()) ? rc.getMessage() : detail);
        problem.setType(URI.create(TYPE_URI_PREFIX + rc.name()));
        problem.setTitle(rc.getMessage());
        problem.setProperty("code", rc.getCode());
        if (errors != null && !errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        applyContext(problem);
        return problem;
    }

    /**
     * 将 ResultCode 映射为 HTTP 状态码。
     * <p>
     * 规则（对齐 治理版API设计.md §3.1/§3.2）：
     * <ol>
     *   <li>若 code 本身是合法 HTTP 状态码（400-599），直接使用。</li>
     *   <li>否则按业务码语义映射（见 {@link #mapBusinessCode}）。</li>
     *   <li>仍未映射则默认 400 BAD_REQUEST 并告警。</li>
     * </ol>
     */
    private static HttpStatus resolveHttpStatus(final ResultCode rc) {
        final int code = rc.getCode();
        final HttpStatus direct = HttpStatus.resolve(code);
        if (direct != null) {
            return direct;
        }
        final HttpStatus mapped = mapBusinessCode(rc);
        if (mapped != null) {
            return mapped;
        }
        log.warn("ResultCode [{}({})] 缺少 HTTP 状态映射，回退到 400 BAD_REQUEST", rc.name(), code);
        return HttpStatus.BAD_REQUEST;
    }

    /**
     * 业务码（1xxx-6xxx）→ HTTP 状态语义映射表。
     * 对齐 治理版API设计.md §3.2。
     */
    private static HttpStatus mapBusinessCode(final ResultCode rc) {
        // 不存在语义 → 404
        if (rc == ResultCode.DATA_NOT_FOUND
                || rc == ResultCode.USER_NOT_FOUND
                || rc == ResultCode.DOCUMENT_NOT_FOUND
                || rc == ResultCode.PROJECT_NOT_FOUND
                || rc == ResultCode.TEST_CASE_NOT_FOUND
                || rc == ResultCode.ROLE_NOT_FOUND
                || rc == ResultCode.PERMISSION_NOT_FOUND
                || rc == ResultCode.THREAD_NOT_FOUND) {
            return HttpStatus.NOT_FOUND;
        }
        // 已存在/冲突/状态不允许 → 409
        if (rc == ResultCode.DATA_ALREADY_EXISTS
                || rc == ResultCode.INVALID_STATUS
                || rc == ResultCode.USER_ALREADY_EXISTS
                || rc == ResultCode.USERNAME_ALREADY_EXISTS
                || rc == ResultCode.EMAIL_ALREADY_EXISTS
                || rc == ResultCode.USERNAME_EXISTS
                || rc == ResultCode.EMAIL_EXISTS
                || rc == ResultCode.DOCUMENT_EXISTS
                || rc == ResultCode.PROJECT_NAME_EXISTS
                || rc == ResultCode.PERMISSION_CODE_ALREADY_EXISTS
                || rc == ResultCode.TEST_CASE_ALREADY_EXISTS) {
            return HttpStatus.CONFLICT;
        }
        // 认证类 → 401
        if (rc == ResultCode.INVALID_CREDENTIALS
                || rc == ResultCode.INVALID_TOKEN
                || rc == ResultCode.WRONG_PASSWORD
                || rc == ResultCode.USER_DISABLED) {
            return HttpStatus.UNAUTHORIZED;
        }
        // 权限类 → 403
        if (rc == ResultCode.NO_PERMISSION
                || rc == ResultCode.NOT_PROJECT_MEMBER
                || rc == ResultCode.CANNOT_DELETE_SELF
                || rc == ResultCode.CANNOT_DISABLE_SELF
                || rc == ResultCode.PROJECT_ARCHIVED) {
            return HttpStatus.FORBIDDEN;
        }
        // 业务/校验/操作失败类 → 400
        if (rc == ResultCode.BUSINESS_ERROR
                || rc == ResultCode.VALIDATION_ERROR
                || rc == ResultCode.OPERATION_FAILED
                || rc == ResultCode.DOCUMENT_LOCKED
                || rc == ResultCode.UNSUPPORTED_DOCUMENT_TYPE
                || rc == ResultCode.FILE_SIZE_EXCEEDED
                || rc == ResultCode.FILE_UPLOAD_FAILED
                || rc == ResultCode.PERMISSION_HAS_CHILDREN
                || rc == ResultCode.INVALID_SWAGGER
                || rc == ResultCode.MISSING_SWAGGER
                || rc == ResultCode.QUOTA_EXCEEDED
                || rc == ResultCode.THREAD_NOT_INTERRUPTED
                || rc == ResultCode.TASK_ALREADY_FINISHED) {
            return HttpStatus.BAD_REQUEST;
        }
        // 外部依赖服务不可用 → 503
        if (rc == ResultCode.AI_SERVICE_UNAVAILABLE) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return null;
    }

    /**
     * 给定裸 code 推断 HTTP 状态（用于 BusinessException code 无对应 ResultCode 的情况）。
     */
    private static HttpStatus resolveHttpStatusByCode(final Integer code) {
        if (code == null) {
            return HttpStatus.BAD_REQUEST;
        }
        final HttpStatus direct = HttpStatus.resolve(code);
        if (direct != null) {
            return direct;
        }
        return HttpStatus.BAD_REQUEST;
    }

    /**
     * 由裸 code 反查 ResultCode（精确匹配 code 值）。
     */
    private static ResultCode resolveResultCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final ResultCode rc : ResultCode.values()) {
            if (rc.getCode().equals(code)) {
                return rc;
            }
        }
        return null;
    }

    /**
     * 填充 instance（请求路径）与 traceId。
     */
    private static void applyContext(final ProblemDetail problem) {
        // instance —— 请求路径
        final HttpServletRequest request = currentRequest();
        if (request != null) {
            final String instance = request.getRequestURI();
            if (instance != null && !instance.isBlank()) {
                problem.setInstance(URI.create(instance));
            }
        }
        // traceId —— 优先 MDC，否则生成（仅用于关联日志，非分布式追踪）
        String traceId = MDC.get(MDC_TRACE_ID);
        if (traceId == null || traceId.isBlank()) {
            traceId = generateTraceId();
            MDC.put(MDC_TRACE_ID, traceId);
        }
        problem.setProperty("traceId", traceId);
    }

    private static HttpServletRequest currentRequest() {
        final RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }

    private static String generateTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
