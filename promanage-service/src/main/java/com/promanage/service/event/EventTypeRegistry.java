package com.promanage.service.event;

import com.promanage.common.event.DomainEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 事件类型注册表（ADR0005）
 * <p>
 * 维护 eventType → DomainEvent 子类 的映射，供 {@link OutboxRelay} 反序列化 outbox
 * payload 时路由到具体事件类型。治理期使用静态注册；未来可改为 Spring Bean 自动扫描。
 * </p>
 * <p>
 * 未注册的事件类型在反序列化时回退到 {@code GenericDomainEvent}，保证不丢事件。
 * </p>
 *
 * @author ProManage Team
 */
public final class EventTypeRegistry {

    private static final Map<String, Class<? extends DomainEvent>> REGISTRY = new ConcurrentHashMap<>();

    private EventTypeRegistry() {
    }

    /**
     * 注册事件类型 → class 映射。
     */
    public static void register(final String eventType, final Class<? extends DomainEvent> type) {
        REGISTRY.put(eventType, type);
    }

    /**
     * 查询事件类型对应的 class；未注册返回 null（由调用方回退到 GenericDomainEvent）。
     */
    public static Class<? extends DomainEvent> classOf(final String eventType) {
        return REGISTRY.get(eventType);
    }

    /**
     * 是否已注册。
     */
    public static boolean isRegistered(final String eventType) {
        return REGISTRY.containsKey(eventType);
    }

    /**
     * 清空注册表（测试用）。
     */
    static void clear() {
        REGISTRY.clear();
    }
}
