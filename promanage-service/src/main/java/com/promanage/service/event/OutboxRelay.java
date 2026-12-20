package com.promanage.service.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.event.DomainEvent;
import com.promanage.common.event.GenericDomainEvent;
import com.promanage.service.entity.EventConsumed;
import com.promanage.service.entity.EventOutbox;
import com.promanage.service.mapper.EventConsumedMapper;
import com.promanage.service.mapper.EventOutboxMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Outbox 投递器（ADR0005）
 * <p>
 * 定时轮询 tb_event_outbox 中待投递（status=0）的事件，反序列化后分发给订阅该事件类型的
 * {@link EventConsumer}。消费幂等通过 (event_id, consumer) 在 tb_event_consumed 去重保证。
 * </p>
 * <p>
 * 投递策略：所有订阅消费者都成功处理（或已幂等跳过）则标记 status=1(已投递)；
 * 任一消费者抛异常则 status 保持 0，retry_count++ 并设置 next_retry_at（指数退避）。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    /** outbox 状态：0待投递 1已投递 2失败 */
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_DELIVERED = 1;
    public static final int STATUS_FAILED = 2;

    /** 最大重试次数（超过则标记失败） */
    public static final int MAX_RETRY = 5;

    private final EventOutboxMapper eventOutboxMapper;
    private final EventConsumedMapper eventConsumedMapper;
    private final ObjectMapper objectMapper;
    private final List<EventConsumer> consumers;

    /** SP-3 R8: self 代理,使 deliver 的 @Transactional 在 relay 的 self-invocation 中生效 */
    @Lazy
    @Autowired
    private OutboxRelay self;

    /**
     * 定时投递待处理事件。治理期应用内投递，未来可替换为 broker。
     */
    @Scheduled(fixedDelayString = "${promanage.outbox.relay-interval-ms:5000}")
    public void relay() {
        final List<EventOutbox> pending = findPending();
        for (final EventOutbox outbox : pending) {
            try {
                self.deliver(outbox);  // SP-3 R8: 经 self 代理触发 @Transactional(rollbackFor = Exception.class)
            } catch (Exception e) {
                log.error("投递事件失败: eventId={}, retry={}",
                        outbox.getEventId(), outbox.getRetryCount(), e);
                markFailedOrRetry(outbox, e);
            }
        }
    }

    /**
     * 查询待投递事件（status=0，且未到下次重试时间）。
     */
    List<EventOutbox> findPending() {
        final LambdaQueryWrapper<EventOutbox> wrapper = new LambdaQueryWrapper<EventOutbox>()
                .eq(EventOutbox::getStatus, STATUS_PENDING)
                .and(w -> w.isNull(EventOutbox::getNextRetryAt)
                        .or().le(EventOutbox::getNextRetryAt, LocalDateTime.now()))
                .last("LIMIT 100");
        return eventOutboxMapper.selectList(wrapper);
    }

    /**
     * 投递单条事件给所有订阅消费者（幂等消费）。
     *
     * @param outbox outbox 记录
     * @throws Exception 反序列化或任一消费者失败时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    void deliver(final EventOutbox outbox) throws Exception {
        final DomainEvent event = deserialize(outbox);
        final List<EventConsumer> subscribers = consumersFor(outbox.getEventType());

        for (final EventConsumer consumer : subscribers) {
            consumeIdempotently(outbox.getEventId(), consumer, event);
        }
        markDelivered(outbox);
    }

    /**
     * 幂等消费：已消费则跳过，否则执行 + 记录。
     */
    void consumeIdempotently(final String eventId, final EventConsumer consumer, final DomainEvent event) throws Exception {
        if (alreadyConsumed(eventId, consumer.consumerName())) {
            log.debug("事件已被消费，幂等跳过: eventId={}, consumer={}", eventId, consumer.consumerName());
            return;
        }
        consumer.consume(event);
        markConsumed(eventId, consumer.consumerName());
    }

    /**
     * 反序列化 payload 为领域事件（按 eventType 路由到具体子类）。
     * <p>
     * 治理期：使用注册的事件类型→class 映射；未注册的按 DomainEvent 通用基类解析。
     * 具体 class 映射由 {@link EventTypeRegistry} 提供。
     * </p>
     */
    DomainEvent deserialize(final EventOutbox outbox) throws Exception {
        final Class<? extends DomainEvent> type = EventTypeRegistry.classOf(outbox.getEventType());
        if (type != null) {
            return objectMapper.readValue(outbox.getPayload(), type);
        }
        // 未注册类型：解析为 GenericDomainEvent（保留全部字段）
        return objectMapper.readValue(outbox.getPayload(), GenericDomainEvent.class);
    }

    private List<EventConsumer> consumersFor(final String eventType) {
        return consumers.stream()
                .filter(c -> c.supports(eventType))
                .collect(Collectors.toList());
    }

    private boolean alreadyConsumed(final String eventId, final String consumerName) {
        final Long count = eventConsumedMapper.selectCount(
                new LambdaQueryWrapper<EventConsumed>()
                        .eq(EventConsumed::getEventId, eventId)
                        .eq(EventConsumed::getConsumer, consumerName));
        return count != null && count > 0;
    }

    private void markConsumed(final String eventId, final String consumerName) {
        final EventConsumed record = new EventConsumed()
                .setEventId(eventId)
                .setConsumer(consumerName)
                .setConsumedAt(LocalDateTime.now());
        eventConsumedMapper.insert(record);
    }

    private void markDelivered(final EventOutbox outbox) {
        outbox.setStatus(STATUS_DELIVERED);
        outbox.setUpdatedAt(LocalDateTime.now());
        eventOutboxMapper.updateById(outbox);
    }

    /**
     * 失败处理：未超 maxRetry 则退避重试，否则标记失败。
     * <p>
     * 注：outbox 表无 error 列（DDL 规格 V2.0.7），失败原因通过日志记录，不持久化到表。
     * </p>
     */
    void markFailedOrRetry(final EventOutbox outbox, final Exception e) {
        final int newRetry = outbox.getRetryCount() + 1;
        if (newRetry >= MAX_RETRY) {
            outbox.setStatus(STATUS_FAILED);
            log.error("事件投递达最大重试次数，标记 FAILED: eventId={}, error={}",
                    outbox.getEventId(), e.toString());
        } else {
            outbox.setStatus(STATUS_PENDING);
            outbox.setNextRetryAt(LocalDateTime.now().plus(backoff(newRetry)));
            log.warn("事件投递失败，将退避重试: eventId={}, retry={}, nextRetryAt={}, error={}",
                    outbox.getEventId(), newRetry, outbox.getNextRetryAt(), e.toString());
        }
        outbox.setRetryCount(newRetry);
        outbox.setUpdatedAt(LocalDateTime.now());
        eventOutboxMapper.updateById(outbox);
    }

    /**
     * 指数退避：2^retry 秒（1, 2, 4, 8, 16...）。
     */
    Duration backoff(final int retry) {
        final long seconds = (long) Math.pow(2, retry);
        return Duration.ofSeconds(Math.min(seconds, 300));
    }
}
