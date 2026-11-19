package com.promanage.service.dto.response;

import lombok.Builder;
import lombok.Data;

/**
 * API Token 签发响应：明文 token 仅在此响应中出现一次
 */
@Data
@Builder
public class ApiTokenCreatedResponse {

    private Long id;

    /** 明文 token（pmp_ 前缀），仅签发时返回一次 */
    private String token;

    private String tokenPrefix;

    private String name;
}
