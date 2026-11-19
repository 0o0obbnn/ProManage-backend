package com.promanage.service.job;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 作业处理器注册表（ADR-0006 TD-03）。
 * <p>
 * 启动时自动发现所有 {@link JobHandler} Spring Bean，按 {@link JobHandler#getType()} 建立路由表。
 * {@link JobService#executeAsync} 通过 {@link #find(String)} 查找对应处理器并分发。
 * </p>
 * <p>
 * 未注册的 type 会被路由到 {@link NoopJobHandler}（默认占位），保证治理期未实现的作业类型
 * 不会 500，而是以"暂未实现"语义成功结束。
 * </p>
 *
 * <author ProManage Team
 * @since 2.0.26
 */
@Slf4j
@Component
public class JobHandlerRegistry {

    private final Map<String, JobHandler> handlers;
    private final NoopJobHandler noopFallback;

    /**
     * Spring 构造注入：收集所有 JobHandler Bean。
     * 重复 type 会抛 IllegalStateException（启动 fail-fast）。
     *
     * @param handlerBeans 所有 JobHandler 实现（Spring 自动注入 List）
     * @param noopFallback NoopJobHandler 占位（排除在去重检查外）
     */
    public JobHandlerRegistry(final List<JobHandler> handlerBeans, final NoopJobHandler noopFallback) {
        this.noopFallback = noopFallback;
        final Map<String, JobHandler> map = new HashMap<>();
        for (final JobHandler handler : handlerBeans) {
            if (handler instanceof NoopJobHandler) {
                continue; // 占位处理器不注册到路由表
            }
            final String type = handler.getType();
            if (type == null || type.isBlank()) {
                throw new IllegalStateException(
                        "JobHandler " + handler.getClass().getName() + " 的 getType() 返回 null/blank");
            }
            if (map.containsKey(type)) {
                throw new IllegalStateException(
                        "作业类型 '" + type + "' 有重复处理器: " +
                        map.get(type).getClass().getName() + " 与 " + handler.getClass().getName());
            }
            map.put(type, handler);
            log.info("注册作业处理器: type={}, handler={}", type, handler.getClass().getSimpleName());
        }
        this.handlers = Collections.unmodifiableMap(map);
        log.info("作业处理器注册完成: 共 {} 个（NoopJobHandler 占位兜底）", map.size());
    }

    /**
     * 查找指定 type 的处理器。
     * <p>
     * 找不到时返回 {@link NoopJobHandler}（而非抛异常），保证未实现 type 优雅降级。
     * 如需严格校验（如校验提交时 type 合法），用 {@link #isRegistered(String)}。
     * </p>
     *
     * @param type 作业类型
     * @return 对应处理器，或 NoopJobHandler
     */
    public JobHandler find(final String type) {
        return Optional.ofNullable(handlers.get(type)).orElse(noopFallback);
    }

    /**
     * 检查指定 type 是否有注册的处理器（排除 Noop 兜底）。
     *
     * @param type 作业类型
     * @return 已注册返回 true，否则 false
     */
    public boolean isRegistered(final String type) {
        return handlers.containsKey(type);
    }

    /**
     * 获取所有已注册的作业类型（只读）。
     *
     * @return 类型集合
     */
    public java.util.Set<String> getRegisteredTypes() {
        return handlers.keySet();
    }
}
