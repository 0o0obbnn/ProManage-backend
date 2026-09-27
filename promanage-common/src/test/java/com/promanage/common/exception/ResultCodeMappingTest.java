package com.promanage.common.exception;

import com.promanage.common.domain.ResultCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ResultCode → HTTP/type 映射完整性测试（M0-05）
 * <p>
 * 遍历 {@link ResultCode} 全部枚举，断言每个码都有合法的 HTTP 状态映射，
 * 且业务码按语义分类映射到正确的状态区间。对齐 ADR 0004 §3.1/§3.2。
 * </p>
 */
class ResultCodeMappingTest {

    /** 业务码（非 HTTP 标准码）必须显式映射，不得落入默认 400 而未审查 */
    private static final Set<ResultCode> BUSINESS_CODES = EnumSet.of(
            ResultCode.BUSINESS_ERROR,          // 1000 → 400
            ResultCode.VALIDATION_ERROR,        // 1001 → 400
            ResultCode.DATA_NOT_FOUND,          // 1002 → 404
            ResultCode.DATA_ALREADY_EXISTS,     // 1003 → 409
            ResultCode.OPERATION_FAILED,        // 1004 → 400
            ResultCode.INVALID_STATUS,          // 1005 → 409
            ResultCode.USER_NOT_FOUND,          // 2001 → 404
            ResultCode.INVALID_CREDENTIALS,     // 2002 → 401
            ResultCode.USER_DISABLED,           // 2003 → 401
            ResultCode.USER_ALREADY_EXISTS,     // 2004 → 409
            ResultCode.USERNAME_EXISTS,         // 2005 → 409
            ResultCode.EMAIL_EXISTS,            // 2006 → 409
            ResultCode.USERNAME_ALREADY_EXISTS, // 2007 → 409
            ResultCode.EMAIL_ALREADY_EXISTS,    // 2008 → 409
            ResultCode.CANNOT_DELETE_SELF,      // 2009 → 403
            ResultCode.CANNOT_DISABLE_SELF,     // 2010 → 403
            ResultCode.INVALID_TOKEN,           // 2011 → 401
            ResultCode.WRONG_PASSWORD,          // 2012 → 401
            ResultCode.DOCUMENT_NOT_FOUND,      // 3001 → 404
            ResultCode.DOCUMENT_EXISTS,         // 3002 → 409
            ResultCode.UNSUPPORTED_DOCUMENT_TYPE, // 3003 → 400
            ResultCode.FILE_SIZE_EXCEEDED,      // 3004 → 400
            ResultCode.FILE_UPLOAD_FAILED,      // 3005 → 400
            ResultCode.DOCUMENT_LOCKED,         // 3006 → 400
            ResultCode.PROJECT_NOT_FOUND,       // 4001 → 404
            ResultCode.PROJECT_NAME_EXISTS,     // 4002 → 409
            ResultCode.NOT_PROJECT_MEMBER,      // 4003 → 403
            ResultCode.PROJECT_ARCHIVED,        // 4004 → 403
            ResultCode.NO_PERMISSION,           // 5001 → 403
            ResultCode.ROLE_NOT_FOUND,          // 5002 → 404
            ResultCode.PERMISSION_NOT_FOUND,    // 5003 → 404
            ResultCode.PERMISSION_CODE_ALREADY_EXISTS, // 5004 → 409
            ResultCode.PERMISSION_HAS_CHILDREN, // 5005 → 400
            ResultCode.TEST_CASE_NOT_FOUND,     // 6001 → 404
            ResultCode.TEST_CASE_ALREADY_EXISTS, // 6002 → 409
            ResultCode.INVALID_SWAGGER,          // 7001 → 400
            ResultCode.MISSING_SWAGGER,          // 7002 → 400
            ResultCode.QUOTA_EXCEEDED,           // 7003 → 400
            ResultCode.THREAD_NOT_FOUND,         // 7004 → 404
            ResultCode.THREAD_NOT_INTERRUPTED,   // 7005 → 400
            ResultCode.TASK_ALREADY_FINISHED,    // 7006 → 400
            ResultCode.AI_SERVICE_UNAVAILABLE   // 7007 → 503
    );

    /** “不存在”语义 → 404 */
    private static final Set<ResultCode> NOT_FOUND_SEMANTICS = EnumSet.of(
            ResultCode.NOT_FOUND, ResultCode.DATA_NOT_FOUND, ResultCode.USER_NOT_FOUND,
            ResultCode.DOCUMENT_NOT_FOUND, ResultCode.PROJECT_NOT_FOUND,
            ResultCode.ROLE_NOT_FOUND, ResultCode.PERMISSION_NOT_FOUND,
            ResultCode.TEST_CASE_NOT_FOUND, ResultCode.THREAD_NOT_FOUND);

    /** “已存在/冲突”语义 → 409 */
    private static final Set<ResultCode> CONFLICT_SEMANTICS = EnumSet.of(
            ResultCode.CONFLICT, ResultCode.DATA_ALREADY_EXISTS, ResultCode.INVALID_STATUS,
            ResultCode.USER_ALREADY_EXISTS, ResultCode.USERNAME_EXISTS, ResultCode.EMAIL_EXISTS,
            ResultCode.USERNAME_ALREADY_EXISTS, ResultCode.EMAIL_ALREADY_EXISTS,
            ResultCode.DOCUMENT_EXISTS, ResultCode.PROJECT_NAME_EXISTS,
            ResultCode.PERMISSION_CODE_ALREADY_EXISTS, ResultCode.TEST_CASE_ALREADY_EXISTS);

    /** “认证”语义 → 401 */
    private static final Set<ResultCode> UNAUTHORIZED_SEMANTICS = EnumSet.of(
            ResultCode.UNAUTHORIZED, ResultCode.INVALID_CREDENTIALS,
            ResultCode.USER_DISABLED, ResultCode.INVALID_TOKEN, ResultCode.WRONG_PASSWORD);

    /** “权限”语义 → 403 */
    private static final Set<ResultCode> FORBIDDEN_SEMANTICS = EnumSet.of(
            ResultCode.FORBIDDEN, ResultCode.NO_PERMISSION, ResultCode.NOT_PROJECT_MEMBER,
            ResultCode.CANNOT_DELETE_SELF, ResultCode.CANNOT_DISABLE_SELF, ResultCode.PROJECT_ARCHIVED);

    @Test
    @DisplayName("全部 ResultCode（除 SUCCESS）都能映射到合法 HTTP 错误状态码（无遗漏）")
    void everyErrorCodeShouldMapToValidHttpStatus() {
        for (ResultCode rc : ResultCode.values()) {
            if (rc == ResultCode.SUCCESS) {
                continue; // 成功码不走错误路径
            }
            ProblemDetail problem = ProblemDetailFactory.of(rc, null);
            int status = problem.getStatus();
            assertTrue(status >= 400 && status < 600,
                    "ResultCode " + rc.name() + "(" + rc.getCode() + ") 映射到非法状态码: " + status);
        }
    }

    @Test
    @DisplayName("全部业务码（1xxx-6xxx）必须显式登记在 BUSINESS_CODES 中")
    void everyBusinessCodeMustBeRegistered() {
        // 防止新增业务码后忘记登记映射：任何 code>=1000 的码必须在 BUSINESS_CODES 集合中
        for (ResultCode rc : ResultCode.values()) {
            if (rc.getCode() >= 1000) {
                assertTrue(BUSINESS_CODES.contains(rc),
                        "业务码 " + rc.name() + "(" + rc.getCode() + ") 未在映射测试中登记，请补充语义映射");
            }
        }
        // 反向：登记集合里的码都必须是业务码
        for (ResultCode rc : BUSINESS_CODES) {
            assertTrue(rc.getCode() >= 1000,
                    "BUSINESS_CODES 错误包含 HTTP 码: " + rc.name());
        }
    }

    @Test
    @DisplayName("“不存在”语义码 → 404")
    void notFoundSemanticsShouldMapTo404() {
        for (ResultCode rc : NOT_FOUND_SEMANTICS) {
            assertEquals(404, ProblemDetailFactory.of(rc, null).getStatus(),
                    rc.name() + " 应映射到 404");
        }
    }

    @Test
    @DisplayName("“已存在/冲突”语义码 → 409")
    void conflictSemanticsShouldMapTo409() {
        for (ResultCode rc : CONFLICT_SEMANTICS) {
            assertEquals(409, ProblemDetailFactory.of(rc, null).getStatus(),
                    rc.name() + " 应映射到 409");
        }
    }

    @Test
    @DisplayName("“认证”语义码 → 401")
    void unauthorizedSemanticsShouldMapTo401() {
        for (ResultCode rc : UNAUTHORIZED_SEMANTICS) {
            assertEquals(401, ProblemDetailFactory.of(rc, null).getStatus(),
                    rc.name() + " 应映射到 401");
        }
    }

    @Test
    @DisplayName("“权限”语义码 → 403")
    void forbiddenSemanticsShouldMapTo403() {
        for (ResultCode rc : FORBIDDEN_SEMANTICS) {
            assertEquals(403, ProblemDetailFactory.of(rc, null).getStatus(),
                    rc.name() + " 应映射到 403");
        }
    }

    @Test
    @DisplayName("type URI 对每个码都唯一且形如 https://promanage/errors/{name}")
    void typeUriShouldBeUniqueAndWellFormed() {
        java.util.Set<String> typeUris = new java.util.HashSet<>();
        for (ResultCode rc : ResultCode.values()) {
            ProblemDetail problem = ProblemDetailFactory.of(rc, null);
            assertNotNull(problem.getType(), rc.name() + " 的 type 不能为 null");
            String uri = problem.getType().toString();
            assertTrue(uri.startsWith("https://promanage/errors/"),
                    rc.name() + " 的 type 格式错误: " + uri);
            assertTrue(typeUris.add(uri),
                    "type URI 重复: " + uri + " (" + rc.name() + ")");
        }
    }
}
