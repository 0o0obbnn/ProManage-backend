package com.promanage.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import org.apache.ibatis.reflection.MetaObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis Plus Meta Object Handler
 * <p>
 * Automatically fills common audit fields during insert and update operations.
 * Fields handled:
 * - createTime: Set on insert
 * - updateTime: Set on insert and update
 * - creatorId: Set on insert (from SecurityContext)
 * - updaterId: Set on update (from SecurityContext)
 * </p>
 *
 * @author ProManage Team
 * @since 2025-09-30
 */
@Component
@Slf4j
public class MyBatisMetaObjectHandler implements MetaObjectHandler {


    @Override
    public void insertFill(final MetaObject metaObject) {
        // Set create time
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());

        // Set update time (same as create time on insert)
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());

        // Set creator ID from security context
        try {
            SecurityUtils.getCurrentUserId().ifPresent(userId ->
                this.strictInsertFill(metaObject, "creatorId", Long.class, userId)
            );
        } catch (Exception e) {
            log.debug("获取安全上下文失败，跳过 creatorId 填充: {}", e.getMessage());
        }

        // Set version to 0 for optimistic locking
        this.strictInsertFill(metaObject, "version", Long.class, 0L);
    }

    @Override
    public void updateFill(final MetaObject metaObject) {
        // Set update time
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());

        // Set updater ID from security context
        try {
            SecurityUtils.getCurrentUserId().ifPresent(userId ->
                this.strictUpdateFill(metaObject, "updaterId", Long.class, userId)
            );
        } catch (Exception e) {
            log.debug("获取安全上下文失败，跳过 updaterId 填充: {}", e.getMessage());
        }
    }
}
