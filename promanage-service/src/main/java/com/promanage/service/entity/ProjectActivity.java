package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_project_activity")
public class ProjectActivity extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long projectId;

    private Long userId;

    private String activityType;

    private String content;
}
