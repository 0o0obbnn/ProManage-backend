package com.promanage.service.integration;

import com.promanage.ServiceTestApplication;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.infrastructure.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BaseEntity软删除行为 characterization test.
 * <p>
 * 在后续重构（AdminController抽Service、WorkspaceController分页重构）前，
 * 捕获 MyBatis-Plus {@code @TableLogic} 在 BaseEntity 上的当前行为，建立安全网：
 * <ul>
 *   <li>插入后 deleted 字段非null且为false</li>
 *   <li>逻辑删除后 selectById 返回 null</li>
 *   <li>逻辑删除后 selectList 不包含已删除记录</li>
 * </ul>
 *
 * @author ProManage Team
 */
@SpringBootTest(classes = ServiceTestApplication.class)
@Transactional
@DisplayName("BaseEntity软删除行为 characterization test")
class BaseEntitySoftDeleteCharacterizationTest {

    @Autowired
    private TaskMapper taskMapper;

    @BeforeEach
    void setUp() {
        // tenant.isolation-enabled=true，需设置租户上下文以通过租户过滤
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    /**
     * 构造一个可成功插入的最小 Task（tb_task.creator_id NOT NULL，
     * 且测试无 SecurityContext，MetaObjectHandler 无法自动填充，需显式设置）。
     */
    private Task newInsertableTask(String title) {
        Task task = new Task();
        task.setTitle(title);
        task.setProjectId(1L);
        task.setCreatorId(1L);
        return task;
    }

    @Test
    @DisplayName("插入Task后deleted字段应为false（非null）")
    void insertedEntityShouldHaveDeletedFalse() {
        Task task = newInsertableTask("characterization test task");
        taskMapper.insert(task);

        Task loaded = taskMapper.selectById(task.getId());
        assertThat(loaded).isNotNull();
        assertThat(loaded.getDeleted()).isNotNull();
        assertThat(loaded.getDeleted()).isEqualTo(false);
    }

    @Test
    @DisplayName("逻辑删除后selectById应返回null")
    void logicallyDeletedEntityShouldNotBeFoundById() {
        Task task = newInsertableTask("to-be-deleted");
        taskMapper.insert(task);

        taskMapper.deleteById(task.getId());
        assertThat(taskMapper.selectById(task.getId())).isNull();
    }

    @Test
    @DisplayName("逻辑删除后selectList应不包含已删除记录")
    void logicallyDeletedEntityShouldBeFilteredInList() {
        Task task = newInsertableTask("filtered-after-delete");
        taskMapper.insert(task);
        Long taskId = task.getId();

        long beforeCount = taskMapper.selectList(null).stream()
                .filter(t -> taskId.equals(t.getId())).count();
        assertThat(beforeCount).isEqualTo(1);

        taskMapper.deleteById(taskId);

        long afterCount = taskMapper.selectList(null).stream()
                .filter(t -> taskId.equals(t.getId())).count();
        assertThat(afterCount).isEqualTo(0);
    }
}
