/**
 * DTO 模块（ADR0003）：跨层数据传输对象与 MapStruct 映射。
 * <p>
 * 不依赖其他应用模块（纯数据载体），可被 api/service 引用。
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {}
)
package com.promanage.dto;
