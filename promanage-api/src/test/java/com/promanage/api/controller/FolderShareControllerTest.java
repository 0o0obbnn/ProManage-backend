package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.support.MyBatisMapperScanTestConfig;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.SecurityConfig;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.IFolderShareService;
import com.promanage.service.impl.DocumentPermissionService;
import com.promanage.service.mapper.AuditLogMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * FolderShareController 公开端点安全测试。
 * <p>
 * accessByToken（{@code GET /api/shares/{token}}）声明 {@code @PreAuthorize("permitAll()")}，
 * 是项目中唯一允许匿名访问的业务端点（见 SecurityScanTest 白名单）。本测试覆盖：
 * <ul>
 *   <li>无效 token 访问公开端点 → 经业务校验后返回 4xx（NOT_FOUND 404）</li>
 *   <li>未认证用户访问受保护的 /api/shares/my → 返回 401</li>
 * </ul>
 */
@WebMvcTest(
        value = FolderShareController.class,
        properties = "spring.main.lazy-initialization=true"
)
@Import({MyBatisMapperScanTestConfig.class, SecurityConfig.class, GlobalExceptionHandler.class})
@DisplayName("FolderShareController 公开端点测试")
class FolderShareControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IFolderShareService folderShareService;

    @MockitoBean
    private DocumentPermissionService documentPermissionService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @MockitoBean
    private AuditLogMapper auditLogMapper;

    @BeforeEach
    void setUp() {
        // 确保安全上下文为空，模拟匿名访问
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("无效 token 访问公开端点 accessByToken 应返回4xx")
    void invalidTokenReturns4xx() throws Exception {
        // 公开端点无需认证；Service 校验 token 无效抛出 NOT_FOUND(404)
        when(folderShareService.validateShareAccess(anyString()))
                .thenThrow(new BusinessException(ResultCode.NOT_FOUND, "分享链接无效"));

        mockMvc.perform(get("/api/shares/invalid-token-xxx"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("未认证用户访问 my-shares 应返回401")
    void unauthenticatedMySharesReturns401() throws Exception {
        // /api/shares/my 声明 isAuthenticated()，匿名访问应被安全过滤器拦截返回 401
        mockMvc.perform(get("/api/shares/my"))
                .andExpect(status().isUnauthorized());
    }
}
