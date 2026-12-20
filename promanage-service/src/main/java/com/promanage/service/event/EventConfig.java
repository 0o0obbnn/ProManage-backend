package com.promanage.service.event;

import com.promanage.common.event.ChangeApprovedEvent;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * 事件类型注册配置（ADR0005 / F1）
 * <p>
 * 应用启动时将具体的领域事件类型注册到 {@link EventTypeRegistry}，
 * 供 {@link OutboxRelay} 反序列化 outbox payload 时路由到具体子类。
 * 未注册的类型会回退到 {@code GenericDomainEvent}，保证不丢事件。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class EventConfig {

    @PostConstruct
    public void registerEventTypes() {
        EventTypeRegistry.register("change.approved", ChangeApprovedEvent.class);
        log.info("已注册领域事件类型: change.approved -> {}", ChangeApprovedEvent.class.getSimpleName());
    }
}
