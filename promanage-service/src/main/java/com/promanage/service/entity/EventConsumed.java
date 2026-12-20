package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 事件消费幂等记录实体（ADR0005）
 * <p>
 * 消费者处理事件前查此表去重。复合主键 (event_id, consumer) 保证同一事件不被同一消费者重复处理。
 * 不继承 {@code BaseEntity}：此表为基础设施表，只有业务键 + 时间戳。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Accessors(chain = true)
@TableName("tb_event_consumed")
public class EventConsumed implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 全局事件ID（UUID）
     */
    private String eventId;

    /**
     * 消费者标识（如 notification-service / audit-service）
     */
    private String consumer;

    /**
     * 消费时间
     */
    private LocalDateTime consumedAt;
}
