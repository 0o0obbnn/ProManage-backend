/**
 * Common 模块（ADR0003）：跨模块共享的领域基础（枚举、异常、结果包装、审计、工具）。
 * <p>
 * 不依赖其他应用模块，处于依赖链最底层。
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {}
)
package com.promanage.common;
