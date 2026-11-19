package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.CreateApiTokenRequest;
import com.promanage.service.dto.response.ApiTokenCreatedResponse;
import com.promanage.service.entity.ApiToken;
import com.promanage.service.mapper.ApiTokenMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ApiTokenServiceImpl 单元测试")
class ApiTokenServiceImplTest {

    private static final Long ORG_ID = 1L;
    private static final Long USER_ID = 9L;

    @Mock
    private ApiTokenMapper apiTokenMapper;

    @InjectMocks
    private ApiTokenServiceImpl apiTokenService;

    private ApiToken token(final Long id, final Long orgId, final Integer status, final LocalDateTime expiresAt) {
        final ApiToken t = new ApiToken();
        t.setId(id);
        t.setOrganizationId(orgId);
        t.setStatus(status);
        t.setExpiresAt(expiresAt);
        t.setTokenHash("hash-" + id);
        return t;
    }

    @Test
    @DisplayName("create：明文含 pmp_ 前缀且仅出现一次；库存哈希与明文 SHA-256 一致")
    void shouldStoreHashNotPlaintext() {
        final CreateApiTokenRequest request = new CreateApiTokenRequest();
        request.setName("CI Token");

        final ApiTokenCreatedResponse response = apiTokenService.create(ORG_ID, USER_ID, request);

        assertThat(response.getToken()).startsWith("pmp_");
        assertThat(response.getToken()).hasSize(ApiTokenServiceImpl.TOKEN_PREFIX.length() + 32);
        assertThat(response.getTokenPrefix()).isEqualTo(response.getToken().substring(0, 12));

        final ArgumentCaptor<ApiToken> captor = ArgumentCaptor.forClass(ApiToken.class);
        verify(apiTokenMapper).insert(captor.capture());
        final ApiToken saved = captor.getValue();
        assertThat(saved.getTokenHash()).isEqualTo(ApiTokenServiceImpl.sha256Hex(response.getToken()));
        assertThat(saved.getTokenHash()).doesNotContain(response.getToken());
        assertThat(saved.getStatus()).isEqualTo(ApiToken.STATUS_ACTIVE);
        assertThat(saved.getScopes()).isEqualTo("read");
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
    }

    @Test
    @DisplayName("validate：有效明文通过且回写 lastUsedAt")
    void shouldValidateActiveToken() {
        final String plaintext = "pmp_" + "a".repeat(32);
        final ApiToken stored = token(7L, ORG_ID, ApiToken.STATUS_ACTIVE, null);
        stored.setTokenHash(ApiTokenServiceImpl.sha256Hex(plaintext));
        when(apiTokenMapper.selectOne(any())).thenReturn(stored);

        assertThat(apiTokenService.validate(plaintext)).isTrue();
        verify(apiTokenMapper).updateById(any(ApiToken.class));
    }

    @Test
    @DisplayName("validate：已吊销/过期/格式非法/未知哈希均拒绝")
    void shouldRejectInvalidTokens() {
        final ApiToken revoked = token(7L, ORG_ID, ApiToken.STATUS_REVOKED, null);
        final ApiToken expired = token(8L, ORG_ID, ApiToken.STATUS_ACTIVE, LocalDateTime.now().minusHours(1));
        expired.setTokenHash(ApiTokenServiceImpl.sha256Hex("pmp_" + "b".repeat(32)));
        when(apiTokenMapper.selectOne(any())).thenReturn(revoked, null, expired);

        assertThat(apiTokenService.validate("pmp_" + "a".repeat(32))).isFalse();
        assertThat(apiTokenService.validate("pmp_" + "c".repeat(32))).isFalse();
        assertThat(apiTokenService.validate("pmp_" + "b".repeat(32))).isFalse();
        assertThat(apiTokenService.validate("not-a-token")).isFalse();
        assertThat(apiTokenService.validate(null)).isFalse();
    }

    @Test
    @DisplayName("revoke：跨组织拒绝")
    void shouldRejectRevokeForOtherOrganization() {
        when(apiTokenMapper.selectById(7L)).thenReturn(token(7L, 2L, ApiToken.STATUS_ACTIVE, null));

        assertThatThrownBy(() -> apiTokenService.revoke(ORG_ID, 7L, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权操作其他组织");
    }

    @Test
    @DisplayName("revoke：已吊销的 Token 幂等返回")
    void shouldReturnIdempotentlyWhenAlreadyRevoked() {
        final ApiToken alreadyRevoked = token(7L, ORG_ID, ApiToken.STATUS_REVOKED, null);
        when(apiTokenMapper.selectById(7L)).thenReturn(alreadyRevoked);

        final ApiToken result = apiTokenService.revoke(ORG_ID, 7L, USER_ID);

        assertThat(result).isSameAs(alreadyRevoked);
        verify(apiTokenMapper).selectById(7L);
        verify(apiTokenMapper, org.mockito.Mockito.times(0)).updateById(any(ApiToken.class));
    }

    @Test
    @DisplayName("listByOrganization：按组织过滤")
    void shouldListByOrganization() {
        when(apiTokenMapper.selectList(any())).thenReturn(List.of(token(1L, ORG_ID, ApiToken.STATUS_ACTIVE, null)));

        final List<ApiToken> result = apiTokenService.listByOrganization(ORG_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOrganizationId()).isEqualTo(ORG_ID);
    }
}
