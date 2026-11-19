package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IApiTokenService;
import com.promanage.service.dto.request.CreateApiTokenRequest;
import com.promanage.service.dto.response.ApiTokenCreatedResponse;
import com.promanage.service.entity.ApiToken;
import com.promanage.service.mapper.ApiTokenMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

/**
 * 开放平台 API Token 服务实现。
 * <p>明文 token 仅在签发响应返回一次；库存 token_prefix（展示前缀）+ SHA-256(token)。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApiTokenServiceImpl implements IApiTokenService {

    static final String TOKEN_PREFIX = "pmp_";
    private static final int RANDOM_PART_LEN = 32;
    private static final int PREFIX_DISPLAY_LEN = 12;
    private static final String DEFAULT_SCOPES = "read";

    private final ApiTokenMapper apiTokenMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional(readOnly = true)
    public List<ApiToken> listByOrganization(final Long organizationId) {
        return apiTokenMapper.selectList(new LambdaQueryWrapper<ApiToken>()
                .eq(ApiToken::getOrganizationId, organizationId)
                .orderByDesc(ApiToken::getCreateTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiTokenCreatedResponse create(final Long organizationId, final Long userId,
                                          final CreateApiTokenRequest request) {
        final String plaintext = TOKEN_PREFIX + randomHex(RANDOM_PART_LEN);
        final ApiToken token = new ApiToken();
        token.setOrganizationId(organizationId);
        token.setUserId(userId);
        token.setName(request.getName());
        token.setTokenPrefix(plaintext.substring(0, PREFIX_DISPLAY_LEN));
        token.setTokenHash(sha256Hex(plaintext));
        token.setScopes(request.getScopes() == null ? DEFAULT_SCOPES : request.getScopes());
        token.setStatus(ApiToken.STATUS_ACTIVE);
        token.setExpiresAt(request.getExpiresAt());
        token.setCreatorId(userId);
        token.setUpdaterId(userId);
        apiTokenMapper.insert(token);
        log.info("签发 API Token, id={}, organizationId={}, userId={}", token.getId(), organizationId, userId);
        return ApiTokenCreatedResponse.builder()
                .id(token.getId())
                .token(plaintext)
                .tokenPrefix(token.getTokenPrefix())
                .name(token.getName())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiToken revoke(final Long organizationId, final Long tokenId, final Long operatorId) {
        final ApiToken token = requireOwnedToken(organizationId, tokenId);
        if (token.getStatus() == ApiToken.STATUS_REVOKED) {
            return token;
        }
        token.setStatus(ApiToken.STATUS_REVOKED);
        token.setUpdaterId(operatorId);
        apiTokenMapper.updateById(token);
        log.info("吊销 API Token, id={}, organizationId={}, operatorId={}", tokenId, organizationId, operatorId);
        return token;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(final Long organizationId, final Long tokenId, final Long operatorId) {
        final ApiToken token = requireOwnedToken(organizationId, tokenId);
        token.setUpdaterId(operatorId);
        apiTokenMapper.deleteById(token.getId());
        log.info("删除 API Token, id={}, organizationId={}, operatorId={}", tokenId, organizationId, operatorId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean validate(final String plaintextToken) {
        if (plaintextToken == null || !plaintextToken.startsWith(TOKEN_PREFIX)
                || plaintextToken.length() != TOKEN_PREFIX.length() + RANDOM_PART_LEN) {
            return false;
        }
        final ApiToken token = apiTokenMapper.selectOne(new LambdaQueryWrapper<ApiToken>()
                .eq(ApiToken::getTokenHash, sha256Hex(plaintextToken))
                .last("LIMIT 1"));
        if (token == null || token.getStatus() != ApiToken.STATUS_ACTIVE) {
            return false;
        }
        if (token.getExpiresAt() != null && token.getExpiresAt().isBefore(LocalDateTime.now())) {
            return false;
        }
        final ApiToken update = new ApiToken();
        update.setId(token.getId());
        update.setLastUsedAt(LocalDateTime.now());
        apiTokenMapper.updateById(update);
        return true;
    }

    private ApiToken requireOwnedToken(final Long organizationId, final Long tokenId) {
        final ApiToken token = apiTokenMapper.selectById(tokenId);
        if (token == null || Boolean.TRUE.equals(token.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "API Token 不存在");
        }
        if (!token.getOrganizationId().equals(organizationId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作其他组织的 API Token");
        }
        return token;
    }

    private String randomHex(final int len) {
        final byte[] bytes = new byte[len / 2];
        secureRandom.nextBytes(bytes);
        final String hex = HexFormat.of().formatHex(bytes);
        return hex.length() >= len ? hex.substring(0, len) : hex;
    }

    static String sha256Hex(final String value) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 缺少 SHA-256 实现", e);
        }
    }
}
