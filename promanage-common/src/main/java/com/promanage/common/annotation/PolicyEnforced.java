package com.promanage.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 安全策略强制标记（TD-04 / ADR-0007）。
 * <p>
 * 标注在 Controller 方法上，表示该操作需要经过 {@code PolicyEnforcementPoint} 安全策略检查。
 * 拦截器查询 {@code tb_security_policy} 中 {@code enabled=true} 且 {@code scope} 匹配的策略：
 * <ul>
 *   <li>若存在 {@code riskLevel=CRITICAL} 或 {@code HIGH} 的策略，则非 SUPER_ADMIN 用户被拒绝（抛 FORBIDDEN）。</li>
 *   <li>SUPER_ADMIN 始终绕过策略检查。</li>
 *   <li>无匹配策略时默认允许（allow-by-default 模式）。</li>
 * </ul>
 * </p>
 * <p>
 * <b>最小可用强制层</b>：产品语义明确前，本注解提供 deny 模式基础能力。
 * 未来可通过扩展 {@code scope} 取值和 {@code riskLevel} 语义实现更精细的策略控制。
 * </p>
 *
 * @param scope 策略范围标识（与 tb_security_policy.scope 列匹配，如 "BATCH_DELETE"、"USER_MANAGE"）
 * @author ProManage Team
 * @since 2.0.26
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PolicyEnforced {

    /**
     * 策略范围标识。
     * <p>
     * 与 {@code tb_security_policy.scope} 列精确匹配（大小写敏感）。
     * 常见值：{@code GLOBAL}（全局）、{@code BATCH_DELETE}（批量删除）、
     * {@code USER_MANAGE}（用户管理）、{@code ORG_CONFIG}（组织配置）。
     * </p>
     *
     * @return scope 标识，默认 GLOBAL
     */
    String scope() default "GLOBAL";
}
