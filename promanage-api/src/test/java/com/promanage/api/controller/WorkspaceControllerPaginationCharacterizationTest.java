package com.promanage.api.controller;

import com.promanage.ProManageApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContext;
import org.springframework.security.test.context.support.WithSecurityContextFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * WorkspaceController myChangeRequests 分页行为 characterization test.
 * <p>
 * 在后续「WorkspaceController分页重构」前，捕获当前手动分页（subList）行为，建立安全网：
 * <ul>
 *   <li>第1页返回 {@code 200} + PageResult 结构（{@code $.code}, {@code $.data},
 *       {@code $.data.list}, {@code $.data.total}, {@code $.data.page}, {@code $.data.pageSize}）</li>
 *   <li>分页参数 {@code page=2 pageSize=5} 返回 {@code 200}（不报错）</li>
 * </ul>
 *
 * <p>注意：{@link com.promanage.api.controller.WorkspaceController#myChangeRequests}
 * 通过 {@code SecurityUtils.getCurrentUserId()} 从认证 details 的 {@code userId} 读取当前用户，
 * 故使用 {@link WithWorkspaceUser} 自定义注解注入含 {@code userId} 的认证上下文。
 *
 * @author ProManage Team
 */
@SpringBootTest(classes = ProManageApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "PROMANAGE_INTEGRATION_TEST", matches = "true",
    disabledReason = "需要完整 H2 schema（tb_change_request 表），当前 test profile 下缺表导致 500。修复 H2 schema 初始化后移除此注解。")
@DisplayName("WorkspaceController myChangeRequests 分页行为 characterization test")
class WorkspaceControllerPaginationCharacterizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithWorkspaceUser(userId = 1L)
    @DisplayName("GET /api/v1/workspaces/my-change-requests 第1页返回PageResult结构")
    void myChangeRequestsReturnsPageResult() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces/my-change-requests")
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").exists())
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.list").exists())
                .andExpect(jsonPath("$.data.total").exists())
                .andExpect(jsonPath("$.data.page").exists())
                .andExpect(jsonPath("$.data.pageSize").exists());
    }

    @Test
    @WithWorkspaceUser(userId = 1L)
    @DisplayName("分页参数 page=2 pageSize=5 返回成功（不报错）")
    void myChangeRequestsSecondPage() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces/my-change-requests")
                        .param("page", "2")
                        .param("pageSize", "5"))
                .andExpect(status().isOk());
    }

    /**
     * 自定义测试注解：注入一个已认证、且 details 中含 {@code userId} 的 SecurityContext，
     * 使 {@code SecurityUtils.getCurrentUserId()} 能解析出用户ID。
     */
    @Target({ElementType.METHOD, ElementType.TYPE})
    @Retention(RetentionPolicy.RUNTIME)
    @WithSecurityContext(factory = WithWorkspaceUserFactory.class)
    private @interface WithWorkspaceUser {
        long userId() default 1L;
    }

    static class WithWorkspaceUserFactory implements WithSecurityContextFactory<WithWorkspaceUser> {
        @Override
        public SecurityContext createSecurityContext(WithWorkspaceUser annotation) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    "mockUser",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER"))
            );
            // SecurityUtils.getCurrentUserId() 先从 details map 读取 userId
            authentication.setDetails(Map.of("userId", annotation.userId()));
            context.setAuthentication(authentication);
            return context;
        }
    }
}
