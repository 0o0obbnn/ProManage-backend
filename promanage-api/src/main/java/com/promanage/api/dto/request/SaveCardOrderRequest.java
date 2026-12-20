package com.promanage.api.dto.request;

import lombok.Data;

import java.util.List;

/**
 * 保存个性化卡片排序请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体强类型 DTO。端点 {@code required=false}（body 可空），
 * {@code cardIds} 可空，Controller 方法体校验非空（保持原 Map 行为：空时返 success:false 而非 400）。
 * </p>
 */
@Data
public class SaveCardOrderRequest {

    /** 卡片 ID 有序列表 */
    private List<String> cardIds;
}
