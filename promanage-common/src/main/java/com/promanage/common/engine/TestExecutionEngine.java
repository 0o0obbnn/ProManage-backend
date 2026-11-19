package com.promanage.common.engine;

/**
 * 可插拔测试执行引擎 SPI（ADR0008）。
 * <p>
 * 为测试平台转型预留的统一执行引擎抽象：治理期仅定义接口与契约，不实现具体引擎。
 * 接一个新引擎 = 实现本接口（或适配器），核心零改动。
 * </p>
 *
 * <h3>引擎分类</h3>
 * <ul>
 *   <li>JVM 内引擎（Karate / DataForge）：直接实现本接口。</li>
 *   <li>进程外引擎（playwright / OCR）：通过适配器（REST/CLI）实现同一接口。</li>
 * </ul>
 *
 * <h3>执行模型</h3>
 * {@link #execute(ExecutionRequest)} 为同步执行语义；异步编排（重试/限流/状态机）交由
 * ADR0006 作业框架承载，引擎通过 {@link ExecutionRequest#getCallbackUrl()} 回报结果。
 *
 * <h3>核心方法</h3>
 * <ul>
 *   <li>{@link #engineType()} —— 声明本引擎处理的 engine_type（如 MANUAL/API/UI/DATA/OCR）。</li>
 *   <li>{@link #supports(String)} —— 能力探测，用于 SPI 路由。</li>
 *   <li>{@link #execute(ExecutionRequest)} —— 同步执行，返回可持久化的 {@link ExecutionResult}。</li>
 * </ul>
 *
 * @author ProManage Team
 * @since 1.0
 * @see ExecutionRequest
 * @see ExecutionResult
 */
public interface TestExecutionEngine {

    /**
     * 声明本引擎处理的引擎类型标识。
     * <p>
     * 约定取值见 ADR0008：{@code MANUAL / API / UI / DATA / OCR}，
     * 与 {@code tb_test_execution.engine_type} 列对齐（varchar(32)）。
     * </p>
     *
     * @return 引擎类型标识（非 null，大写）
     */
    String engineType();

    /**
     * 能力探测：本引擎是否支持指定的 engineType。
     * <p>
     * 默认按 {@link #engineType()} 精确匹配（大小写不敏感），
     * 一个引擎支持多种类型时可覆写本方法。
     * </p>
     *
     * @param engineType 引擎类型标识
     * @return 支持返回 true，否则 false
     */
    default boolean supports(final String engineType) {
        return engineType != null && engineType().equalsIgnoreCase(engineType);
    }

    /**
     * 同步执行一次测试用例。
     * <p>
     * 引擎应阻塞直到执行结束并返回终态 {@link ExecutionResult}；
     * 结果字段须可直接持久化到 {@code tb_test_execution}（status / result_json / artifact_ref / engine_type）。
     * </p>
     * <p>
     * 实现约定：执行失败应封装进 {@link ExecutionResult#getStatus()}=FAILED 与
     * {@link ExecutionResult#getErrorMessage()}，尽量不抛异常；仅在不可恢复错误（如参数非法）时抛出。
     * </p>
     *
     * @param request 执行请求契约（非 null）
     * @return 执行结果契约（非 null）
     */
    ExecutionResult execute(ExecutionRequest request);
}
