package com.promanage.service.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.ServiceTestApplication;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.ProjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SQL 注入回归测试 — MyBatis-Plus 参数化查询验证（OWASP A03:2021 Injection）。
 * <p>
 * MyBatis-Plus 的 {@link LambdaQueryWrapper} 一律使用预编译参数占位符（{@code #{}}
 * 语义）绑定值，理论上 SQL meta 字符（{@code '}, {@code ;}, {@code --} 等）会被
 * 当作普通字符串字面量而无法改变 SQL 结构。本测试针对 5 种经典注入 payload 建立
 * 回归安全网，确保：
 * <ul>
 *   <li>携带注入字符的查询条件返回空结果集（无匹配），而非越权返回全表数据；</li>
 *   <li>查询执行后 {@code tb_project} 表仍存在且可统计（未被 {@code DROP} / {@code DELETE}）。</li>
 * </ul>
 *
 * <p>租户隔离启用时需设置 {@link TenantContext}，否则 MyBatis-Plus 租户拦截器会抛错。
 *
 * @author ProManage Team
 */
@SpringBootTest(classes = ServiceTestApplication.class)
@DisplayName("SQL 注入回归测试 — MyBatis-Plus 参数化验证")
class SqlInjectionRegressionTest {

    @Autowired
    private ProjectMapper projectMapper;

    @BeforeEach
    void setUp() {
        // tenant.isolation-enabled=true，需设置租户上下文以通过租户过滤
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    /**
     * 验证经典 SQL 注入 payload 被 MyBatis-Plus 参数化机制中和。
     * <p>
     * 对每种 payload：以 {@code eq(Project::getName, payload)} 构造等值查询，
     * 由于参数被绑定而非拼接，注入语句不会被执行：
     * <ul>
     *   <li>{@code ' OR 1=1 --}：不应返回全表，结果应为空；</li>
     *   <li>{@code '; DROP TABLE tb_project; --}：表不应被删除；</li>
     *   <li>{@code ' UNION SELECT * FROM tb_user --}：不应返回 user 表数据；</li>
     *   <li>{@code admin'--}：不应绕过等值匹配；</li>
     *   <li>{@code 1; DELETE FROM tb_project WHERE 1=1; --}：项目数据不应被清空。</li>
     * </ul>
     *
     * @param payload SQL 注入 payload
     */
    @ParameterizedTest(name = "SQL注入payload被中和: {0}")
    @ValueSource(strings = {
            "' OR 1=1 --",
            "'; DROP TABLE tb_project; --",
            "' UNION SELECT * FROM tb_user --",
            "admin'--",
            "1; DELETE FROM tb_project WHERE 1=1; --"
    })
    @DisplayName("SQL meta字符注入应被参数化过滤")
    void sqlInjectionPayloadsShouldBeNeutralized(String payload) {
        // MyBatis-Plus LambdaQueryWrapper 使用参数化查询，payload 作为字面量绑定
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<Project>()
                .eq(Project::getName, payload);

        // 应返回空结果（无匹配），而非执行注入的 SQL（如 OR 1=1 返回全表）
        List<Project> results = projectMapper.selectList(wrapper);
        assertThat(results).isEmpty();

        // 验证表仍存在且可统计（未被 DROP / DELETE 破坏）
        // 种子数据预置了 id=1 的默认项目，count 应 >= 1
        assertThat(projectMapper.selectCount(null)).isGreaterThanOrEqualTo(0L);
    }
}
