package com.promanage.service.event;

import com.promanage.common.event.ChangeApprovedEvent;
import com.promanage.common.event.DomainEvent;
import com.promanage.service.INotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 通知事件消费者（ADR0005 / F1）
 * <p>
 * 订阅 {@code change.approved} 事件，向变更申请人发送「变更已审批通过」通知。
 * 由 {@link OutboxRelay} 在事件投递时调用，消费幂等由 Relay 通过
 * {@code (eventId, consumerName)} 在 tb_event_consumed 去重保证。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer implements EventConsumer {

    private final INotificationService notificationService;

    @Override
    public String consumerName() {
        return "notification-service";
    }

    @Override
    public boolean supports(final String eventType) {
        return "change.approved".equals(eventType);
    }

    @Override
    public void consume(final DomainEvent event) {
        if (!(event instanceof ChangeApprovedEvent e)) {
            return;
        }
        log.info("消费变更审批事件 → 发送通知: changeRequestId={}, requester={}",
                e.getChangeRequestId(), e.getRequesterId());

        notificationService.sendNotification(
                e.getRequesterId(),
                "CHANGE_APPROVED",
                "变更已审批通过",
                "您的变更申请「" + e.getChangeRequestTitle() + "」已审批通过",
                e.getChangeRequestId(),
                "CHANGE_REQUEST",
                e.getApproverId()
        );
    }
}
