package com.promanage.service;

import com.promanage.service.dto.request.CreateApiTokenRequest;
import com.promanage.service.dto.response.ApiTokenCreatedResponse;
import com.promanage.service.entity.ApiToken;

import java.util.List;

/**
 * 开放平台 API Token 服务
 */
public interface IApiTokenService {

    /** 按组织列出全部 Token（不含明文与哈希） */
    List<ApiToken> listByOrganization(Long organizationId);

    /** 签发 Token：明文仅随返回值出现一次 */
    ApiTokenCreatedResponse create(Long organizationId, Long userId, CreateApiTokenRequest request);

    /** 吊销 Token */
    ApiToken revoke(Long organizationId, Long tokenId, Long operatorId);

    /** 删除 Token（逻辑删除） */
    void delete(Long organizationId, Long tokenId, Long operatorId);

    /** 校验明文 token 是否有效（哈希查找 + 状态/过期检查），供鉴权过滤链使用 */
    boolean validate(String plaintextToken);
}
