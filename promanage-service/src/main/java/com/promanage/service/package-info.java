/**
 * Service 模块（ADR0003）：业务逻辑层（实体、Mapper、Service 实现、领域事件、作业、通知）。
 * <p>
 * 依赖 common（领域基础/枚举/异常）与 infrastructure（缓存/租户/安全工具）。
 * 业务包重组（step2）后，本模块将按 iam/project/task/document 等 bounded context 拆分。
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"common", "infrastructure", "dto"}
)
package com.promanage.service;
