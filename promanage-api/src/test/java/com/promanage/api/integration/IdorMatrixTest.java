package com.promanage.api.integration;

import com.promanage.ProManageApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * IDOR（Insecure Direct Object Reference）越权矩阵测试 — OWASP A01:2021 Broken Access Control。
 * <p>
 * 覆盖核心资源（项目 / 任务 / 文档 / 变更请求）的越权访问场景：
 * <ul>
 *   <li>已认证但无权限的用户访问不存在的资源 ID 时，不应返回 500（信息泄露），而应返回 4xx。</li>
 *   <li>未认证访问受保护资源时应返回 401，而非泄露内部路由或堆栈信息。</li>
 * </ul>
 * 选用大资源 ID（99999）确保数据库中不存在该记录，从而聚焦于
 * “资源不存在时的响应行为”而非“真实资源的鉴权逻辑”。
 *
 * @author ProManage Team
 */
@SpringBootTest(classes = ProManageApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("IDOR 越权矩阵测试 — OWASP A01:2021")
class IdorMatrixTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * 已认证用户访问不存在的资源 ID 应返回 4xx（404 或 403），
     * 而非 500（会暴露内部异常/堆栈信息，违反 OWASP 信息泄露最小化原则）。
     * <p>
     * 资源 ID 99999 在测试库中不存在，确保测试关注的是“缺失资源的处理路径”，
     * 而非具体鉴权决策（那部分由各 Controller 的权限测试覆盖）。
     *
     * @param path 受保护资源的 API 路径
     */
    @ParameterizedTest(name = "无权限用户访问 {0} 应返回 4xx")
    @ValueSource(strings = {
            "/api/v1/projects/99999",
            "/api/v1/tasks/99999",
            "/api/v1/documents/99999",
            "/api/v1/change-requests/99999",
    })
    @WithMockUser(authorities = {"project:view"})
    @DisplayName("无权限用户访问不存在的资源ID应返回404或403（非500信息泄露）")
    void accessNonExistentResourceShouldNotLeakInfo(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().is4xxClientError());
    }

    /**
     * 未认证（无 Bearer token）访问受保护资源应返回 401 Unauthorized。
     * <p>
     * 验证 SecurityFilterChain 对未认证请求的拦截，而非泄露后端路由存在性。
     */
    @Test
    @DisplayName("未认证访问受保护资源应返回401")
    void unauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/projects/1"))
                .andExpect(status().isUnauthorized());
    }
}
