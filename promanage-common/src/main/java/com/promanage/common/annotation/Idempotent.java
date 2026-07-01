package com.promanage.common.annotation;

import java.time.Duration;

/**
 * 标注写操作端点支持幂等键去重（ADR0004 / API 设计 §5）。
 * <p>
 * 被标注的端点在请求携带 {@code Idempotency-Key} 头时，服务端以
 * {@code (用户 + 端点 + key)} 去重：首次执行并缓存响应（TTL 内），
 * 相同 key 的重复请求直接返回首次结果，不重复执行业务逻辑。
 * </p>
 * <p>
 * 未携带 {@code Idempotency-Key} 头时不保证幂等（向后兼容）。
 * 仅应用于非幂等写操作（POST 创建、触发执行/审批），不得用于 GET 等本身幂等方法。
 * </p>
 *
 * @author ProManage Team
 * @since M0-07
 */
@java.lang.annotation.Target({java.lang.annotation.ElementType.METHOD})
@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * 幂等缓存有效期，默认 24 小时（ISO-8601 duration 字符串）。
     * <p>到期后相同 key 视为新请求；迟到重放由 DB 唯一索引兜底（API 设计 §5）。</p>
     */
    String ttl()default "PT24H";
}
