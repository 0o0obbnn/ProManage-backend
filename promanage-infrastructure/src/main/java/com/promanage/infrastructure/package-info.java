/**
 * Infrastructure 模块（ADR0003）：横切基础设施（缓存、安全配置、租户隔离、过滤器、拦截器）。
 * <p>
 * 不依赖业务层，提供技术能力。
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"common"}
)
package com.promanage.infrastructure;
