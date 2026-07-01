/**
 * API 模块（ADR0003）：REST 控制器、API 级 DTO、全局异常处理、WebSocket 端点。
 * <p>
 * 技术分层现状下，API 层依赖 service（业务逻辑）、infrastructure（安全/拦截器配置）、dto。
 * 业务包重组（ADR0003 step2，M1+）后，本模块将按 bounded context 进一步细分。
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"service", "infrastructure", "dto", "common"}
)
package com.promanage.api;
