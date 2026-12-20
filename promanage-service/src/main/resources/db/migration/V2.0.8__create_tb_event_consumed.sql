-- V2.0.8 — tb_event_consumed（ADR0005 幂等消费记录）
-- 消费者处理事件前查此表去重，复合主键 (event_id, consumer) 保证幂等。
CREATE TABLE IF NOT EXISTS tb_event_consumed (
    event_id    varchar(64)  NOT NULL,
    consumer    varchar(128) NOT NULL,              -- 消费者标识
    consumed_at timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (event_id, consumer)
);
