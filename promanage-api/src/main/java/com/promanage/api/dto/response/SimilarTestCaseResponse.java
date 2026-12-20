package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 相似测试用例推荐响应DTO
 * <p>
 * 基于标签和步骤关键词相似度推荐的测试用例
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-08
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "相似测试用例推荐")
public class SimilarTestCaseResponse {

    @Schema(description = "测试用例ID", example = "2")
    private Long id;

    @Schema(description = "测试用例标题", example = "用户注册功能测试")
    private String title;

    @Schema(description = "测试用例类型", example = "FUNCTIONAL")
    private String type;

    @Schema(description = "测试用例状态 (0-草稿, 1-待执行, 2-执行中, 3-通过, 4-失败, 5-阻塞, 6-跳过)", example = "1")
    private Integer status;

    @Schema(description = "优先级：1-低，2-中，3-高，4-紧急", example = "2")
    private Integer priority;

    @Schema(description = "模块名称", example = "用户管理")
    private String module;

    @Schema(description = "标签", example = "登录,用户认证,核心功能")
    private String tags;

    @Schema(description = "相似度分数 (0.0~1.0)", example = "0.75")
    private Double similarityScore;

    @Schema(description = "匹配信号列表（解释推荐理由）", example = "[\"shared_tag:登录\", \"same_module:用户管理\"]")
    private List<String> matchedSignals;
}
