package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.common.enums.UserStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.dto.OrganizationMemberDTO;
import com.promanage.dto.OrganizationSettingsDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IOrganizationService;
import com.promanage.service.ILicenseService;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.IPermissionService;
import com.promanage.service.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 组织服务实现类
 * <p>
 * 提供组织管理相关的业务逻辑实现
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-06
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationServiceImpl extends ServiceImpl<OrganizationMapper, Organization> implements IOrganizationService {

    private static final String DEFAULT_SUBSCRIPTION_PLAN = "FREE";
    private static final boolean DEFAULT_ORGANIZATION_ACTIVE = true;
    private static final int DEFAULT_DIGEST_FREQUENCY_DAYS = 1;
    private static final int DEFAULT_PASSWORD_MIN_LENGTH = 8;
    private static final int DEFAULT_SESSION_TIMEOUT_MINUTES = 60;
    private static final boolean DEFAULT_REQUIRE_SPECIAL_CHAR = true;
    private static final boolean DEFAULT_TWO_FACTOR_ENABLED = false;
    private static final String DEFAULT_PROJECT_VISIBILITY = "PRIVATE";
    private static final boolean DEFAULT_ALLOW_PUBLIC_PROJECTS = true;
    private static final int DEFAULT_MAX_PROJECTS = 100;
    private static final int DEFAULT_MAX_MEMBERS = 50;
    private static final long DEFAULT_STORAGE_LIMIT_MB = 10_240L;

    private final OrganizationMapper organizationMapper;
    private final ProjectMapper projectMapper;
    private final IUserService userService;
    private final IPermissionService permissionService;
    private final ILicenseService licenseService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    private Organization loadActiveOrganizationOrThrow(final Long id) {
        final Organization organization = organizationMapper.selectById(id);
        if (organization == null || Boolean.TRUE.equals(organization.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "组织不存在");
        }
        return organization;
    }

    private void assertOrganizationMember(final Long userId, final Long organizationId) {
        if (!permissionService.isOrganizationMember(userId, organizationId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该组织成员，无权访问");
        }
    }

    private void assertOrganizationAdmin(final Long userId, final Long organizationId) {
        if (!permissionService.isOrganizationAdmin(userId, organizationId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该组织管理员，无权操作");
        }
    }

    private void ensureSlugAvailable(final String slug, final Long ignoreId) {
        if (StringUtils.isBlank(slug)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "组织标识符不能为空");
        }
        final LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Organization::getSlug, slug)
               .isNull(Organization::getDeleted);
        if (ignoreId != null) {
            wrapper.ne(Organization::getId, ignoreId);
        }
        if (organizationMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "组织标识符已存在");
        }
    }

    @Override
    public Organization getOrganizationById(final Long id, final Long userId) {
        assertOrganizationMember(userId, id);
        return loadActiveOrganizationOrThrow(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Organization createOrganization(final Organization organization, final Long creatorId) {
        log.info("创建组织: {}, 创建者ID: {}", organization.getName(), creatorId);

        ensureSlugAvailable(organization.getSlug(), null);

        final LocalDateTime now = LocalDateTime.now();
        organization.setCreatedBy(creatorId);
        organization.setUpdatedBy(creatorId);
        organization.setCreatedAt(now);
        organization.setUpdatedAt(now);
        if (organization.getIsActive() == null) {
            organization.setIsActive(DEFAULT_ORGANIZATION_ACTIVE);
        }
        if (StringUtils.isBlank(organization.getSubscriptionPlan())) {
            organization.setSubscriptionPlan(DEFAULT_SUBSCRIPTION_PLAN);
        }
        organization.setDeleted(false);
        organization.setDeletedBy(null);

        organizationMapper.insert(organization);
        licenseService.ensureTrialLicense(organization.getId(), creatorId);

        log.info("组织创建成功, ID: {}", organization.getId());
        return organization;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Organization updateOrganization(final Organization organization, final Long updaterId) {
        assertOrganizationAdmin(updaterId, organization.getId());
        log.info("更新组织: {}, 更新者ID: {}", organization.getId(), updaterId);

        final Organization persisted = loadActiveOrganizationOrThrow(organization.getId());

        if (!Objects.equals(persisted.getSlug(), organization.getSlug())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "组织标识符不允许修改");
        }

        organization.setUpdatedBy(updaterId);
        organization.setUpdatedAt(LocalDateTime.now());
        organization.setVersion(persisted.getVersion());

        organizationMapper.updateById(organization);

        log.info("组织更新成功, ID: {}", organization.getId());
        return organization;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrganization(final Long id, final Long deleterId) {
        log.info("删除组织: {}, 删除者ID: {}", id, deleterId);

        assertOrganizationAdmin(deleterId, id);
        final Organization organization = loadActiveOrganizationOrThrow(id);

        organization.setDeleted(true);
        organization.setDeletedBy(deleterId);
        organizationMapper.updateById(organization);

        log.info("组织删除成功, ID: {}", id);
    }

    @Override
    public Organization getOrganizationBySlug(final String slug) {
        log.debug("根据标识符获取组织: {}", slug);
        
        final LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Organization::getSlug, slug)
               .isNull(Organization::getDeleted);
        
        return organizationMapper.selectOne(wrapper);
    }

    @Override
    public boolean isSlugExists(final String slug) {
        final LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Organization::getSlug, slug)
               .isNull(Organization::getDeleted);
        
        return organizationMapper.selectCount(wrapper) > 0;
    }

    @Override
    public PageResult<Organization> listOrganizations(final Long requesterId, final Integer page, final Integer pageSize, final String keyword, final Boolean isActive) {
        log.debug("分页查询组织列表, requesterId: {}, page: {}, pageSize: {}, keyword: {}, isActive: {}",
                requesterId, page, pageSize, keyword, isActive);

        final int currentPage = page == null || page < 1 ? 1 : page;
        final int size = pageSize == null || pageSize < 1 ? 20 : pageSize;

        final Page<Organization> pageParam = new Page<>(currentPage, size);
        final LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();

        wrapper.isNull(Organization::getDeleted);

        if (!permissionService.isSuperAdmin(requesterId)) {
            final User requester = userService.getById(requesterId);
            if (requester == null || requester.getOrganizationId() == null) {
                throw new BusinessException(ResultCode.FORBIDDEN, "当前用户未关联组织，无法查询");
            }
            wrapper.eq(Organization::getId, requester.getOrganizationId());
        }

        if (StringUtils.isNotBlank(keyword)) {
            wrapper.and(w -> w.like(Organization::getName, keyword)
                    .or()
                    .like(Organization::getSlug, keyword));
        }

        if (isActive != null) {
            wrapper.eq(Organization::getIsActive, isActive);
        }

        wrapper.orderByDesc(Organization::getCreateTime);

        final IPage<Organization> result = organizationMapper.selectPage(pageParam, wrapper);

        return PageResult.of(
                result.getRecords(),
                result.getTotal(),
                (int) result.getCurrent(),
                (int) result.getSize()
        );
    }

    @Override
    public List<Organization> listUserOrganizations(final Long userId) {
        log.debug("获取用户所属的组织列表, 用户ID: {}", userId);
        
        final User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "用户不存在");
        }
        
        final LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Organization::getId, user.getOrganizationId())
               .isNull(Organization::getDeleted);
        
        return organizationMapper.selectList(wrapper);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<OrganizationMemberDTO> listOrganizationMembers(final Long organizationId, final Long requesterId, final Integer page, final Integer pageSize) {
        log.debug("获取组织成员列表, 组织ID: {}, 请求者ID: {}, page: {}, pageSize: {}", organizationId, requesterId, page, pageSize);

        assertOrganizationMember(requesterId, organizationId);
        loadActiveOrganizationOrThrow(organizationId);

        final int currentPage = page == null || page < 1 ? 1 : page;
        final int size = pageSize == null || pageSize < 1 ? 20 : pageSize;

        final List<User> members = userService.listByOrganizationId(organizationId);
        if (members == null || members.isEmpty()) {
            return PageResult.of(Collections.emptyList(), 0L, currentPage, size);
        }

        final List<OrganizationMemberDTO> dtoList = members.stream()
                .map(u -> OrganizationMemberDTO.builder()
                        .id(u.getId())
                        .username(u.getUsername())
                        .realName(u.getRealName())
                        .email(u.getEmail())
                        .position(u.getPosition())
                        .status(UserStatus.getByCode(u.getStatus()))
                        .lastLoginTime(u.getLastLoginTime())
                        .build())
                .collect(Collectors.toList());

        final int total = dtoList.size();
        final int fromIndex = Math.min((currentPage - 1) * size, total);
        final int toIndex = Math.min(fromIndex + size, total);

        final List<OrganizationMemberDTO> pageData = fromIndex >= toIndex ? Collections.emptyList() : dtoList.subList(fromIndex, toIndex);

        return PageResult.of(pageData, (long) total, currentPage, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateOrganization(final Long id, final Long updaterId) {
        assertOrganizationAdmin(updaterId, id);
        log.info("激活组织: {}, 更新者ID: {}", id, updaterId);

        final Organization organization = loadActiveOrganizationOrThrow(id);

        organization.setIsActive(true);
        organization.setUpdatedAt(LocalDateTime.now());
        organization.setUpdatedBy(updaterId);
        organizationMapper.updateById(organization);

        log.info("组织激活成功, ID: {}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deactivateOrganization(final Long id, final Long updaterId) {
        assertOrganizationAdmin(updaterId, id);
        log.info("停用组织: {}, 更新者ID: {}", id, updaterId);

        final Organization organization = loadActiveOrganizationOrThrow(id);

        organization.setIsActive(false);
        organization.setUpdatedAt(LocalDateTime.now());
        organization.setUpdatedBy(updaterId);
        organizationMapper.updateById(organization);

        log.info("组织停用成功, ID: {}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSubscriptionPlan(final Long id, final String subscriptionPlan, final LocalDateTime expiresAt, final Long updaterId) {
        // Subscription plan changes require admin permission
        if (!permissionService.isOrganizationAdmin(updaterId, id)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该组织管理员，无权修改订阅计划");
        }
        log.info("更新组织订阅计划: {}, 计划: {}, 过期时间: {}, 更新者ID: {}",
                id, subscriptionPlan, expiresAt, updaterId);

        final Organization organization = loadActiveOrganizationOrThrow(id);

        organization.setSubscriptionPlan(subscriptionPlan);
        organization.setSubscriptionExpiresAt(expiresAt);
        organization.setUpdatedAt(LocalDateTime.now());
        organization.setUpdatedBy(updaterId);
        organizationMapper.updateById(organization);
        
        log.info("组织订阅计划更新成功, ID: {}", id);
    }

    @Override
    public boolean isUserInOrganization(final Long organizationId, final Long userId) {
        log.debug("检查用户是否属于组织, 组织ID: {}, 用户ID: {}", organizationId, userId);
        
        final User user = userService.getById(userId);
        return user != null && organizationId.equals(user.getOrganizationId());
    }

    @Override
    public long getMemberCount(final Long organizationId) {
        log.debug("获取组织成员数量, 组织ID: {}", organizationId);

        return userService.countByOrganizationId(organizationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMember(final Long organizationId, final Long userId, final String roleCode) {
        // SP-2 S8: 对象级校验下沉 Service —— 仅目标组织管理员可增删成员，防止跨组织越权
        assertOrganizationAdmin(SecurityUtils.getCurrentUserIdOrThrow(), organizationId);
        log.info("添加组织成员, 组织ID: {}, 用户ID: {}, 角色: {}", organizationId, userId, roleCode);
        loadActiveOrganizationOrThrow(organizationId);
        final User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "用户不存在: " + userId);
        }
        user.setOrganizationId(organizationId);
        userService.update(userId, user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeMember(final Long organizationId, final Long userId) {
        // SP-2 S8: 对象级校验下沉 Service —— 仅目标组织管理员可增删成员，防止跨组织越权
        assertOrganizationAdmin(SecurityUtils.getCurrentUserIdOrThrow(), organizationId);
        log.info("移除组织成员, 组织ID: {}, 用户ID: {}", organizationId, userId);
        final User user = userService.getById(userId);
        if (user != null && organizationId.equals(user.getOrganizationId())) {
            user.setOrganizationId(null);
            userService.update(userId, user);
        }
    }

    @Override
    public long getProjectCount(final Long organizationId) {
        log.debug("获取组织项目数量, 组织ID: {}", organizationId);

        final LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getOrganizationId, organizationId)
               .isNull(Project::getDeleted);

        return projectMapper.selectCount(wrapper);
    }

    @Override
    public OrganizationSettingsDTO getOrganizationSettings(final Long organizationId, final Long userId) {
        assertOrganizationMember(userId, organizationId);
        log.debug("获取组织设置, 组织ID: {}", organizationId);

        final Organization organization = loadActiveOrganizationOrThrow(organizationId);

        if (StringUtils.isBlank(organization.getSettings())) {
            return buildDefaultSettings();
        }

        try {
            final OrganizationSettingsDTO parsed = objectMapper.readValue(organization.getSettings(), OrganizationSettingsDTO.class);
            return normalizeSettings(parsed);
        } catch (JsonProcessingException e) {
            log.error("解析组织设置失败, organizationId={}", organizationId, e);
            return buildDefaultSettings();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrganizationSettingsDTO updateOrganizationSettings(final Long organizationId,
                                                              final OrganizationSettingsDTO settings,
                                                              final Long updaterId) {
        // Settings changes require admin permission
        assertOrganizationAdmin(updaterId, organizationId);
        log.info("更新组织设置, 组织ID: {}, 更新者ID: {}", organizationId, updaterId);

        final Organization organization = loadActiveOrganizationOrThrow(organizationId);

        final OrganizationSettingsDTO normalizedSettings = normalizeSettings(settings);
        validateSettings(normalizedSettings);

        String settingsJson;
        try {
            settingsJson = objectMapper.writeValueAsString(normalizedSettings);
        } catch (JsonProcessingException e) {
            log.error("序列化组织设置失败, organizationId={}", organizationId, e);
            throw new BusinessException(ResultCode.PARAM_ERROR, "设置格式错误", e);
        }

        organization.setSettings(settingsJson);
        organization.setUpdatedAt(LocalDateTime.now());
        organization.setUpdatedBy(updaterId);
        organizationMapper.updateById(organization);

        log.info("组织设置更新成功, ID: {}", organizationId);
        return normalizedSettings;
    }

    private OrganizationSettingsDTO buildDefaultSettings() {
        return OrganizationSettingsDTO.builder()
                .notification(OrganizationSettingsDTO.NotificationSettings.builder()
                        .emailEnabled(true)
                        .inAppEnabled(true)
                        .websocketEnabled(true)
                        .digestFrequencyDays(DEFAULT_DIGEST_FREQUENCY_DAYS)
                        .build())
                .security(OrganizationSettingsDTO.SecuritySettings.builder()
                        .passwordMinLength(DEFAULT_PASSWORD_MIN_LENGTH)
                        .passwordRequireSpecialChar(DEFAULT_REQUIRE_SPECIAL_CHAR)
                        .sessionTimeoutMinutes(DEFAULT_SESSION_TIMEOUT_MINUTES)
                        .twoFactorAuthEnabled(DEFAULT_TWO_FACTOR_ENABLED)
                        .ipWhitelist(new ArrayList<>())
                        .build())
                .project(OrganizationSettingsDTO.ProjectSettings.builder()
                        .defaultVisibility(DEFAULT_PROJECT_VISIBILITY)
                        .allowPublicProjects(DEFAULT_ALLOW_PUBLIC_PROJECTS)
                        .maxProjects(DEFAULT_MAX_PROJECTS)
                        .maxMembersPerProject(DEFAULT_MAX_MEMBERS)
                        .storageLimitMb(DEFAULT_STORAGE_LIMIT_MB)
                        .build())
                .custom(new HashMap<>())
                .build();
    }

    private OrganizationSettingsDTO normalizeSettings(final OrganizationSettingsDTO settings) {
        if (settings == null) {
            return buildDefaultSettings();
        }

        OrganizationSettingsDTO.NotificationSettings notification = settings.getNotification();
        if (notification == null) {
            notification = OrganizationSettingsDTO.NotificationSettings.builder().build();
        }
        OrganizationSettingsDTO.SecuritySettings security = settings.getSecurity();
        if (security == null) {
            security = OrganizationSettingsDTO.SecuritySettings.builder().build();
        }
        OrganizationSettingsDTO.ProjectSettings project = settings.getProject();
        if (project == null) {
            project = OrganizationSettingsDTO.ProjectSettings.builder().build();
        }

        final OrganizationSettingsDTO.NotificationSettings normalizedNotification = OrganizationSettingsDTO.NotificationSettings.builder()
                .emailEnabled(notification.getEmailEnabled() != null ? notification.getEmailEnabled() : Boolean.TRUE)
                .inAppEnabled(notification.getInAppEnabled() != null ? notification.getInAppEnabled() : Boolean.TRUE)
                .websocketEnabled(notification.getWebsocketEnabled() != null ? notification.getWebsocketEnabled() : Boolean.TRUE)
                .digestFrequencyDays(notification.getDigestFrequencyDays() != null ? notification.getDigestFrequencyDays() : DEFAULT_DIGEST_FREQUENCY_DAYS)
                .build();

        final OrganizationSettingsDTO.SecuritySettings normalizedSecurity = OrganizationSettingsDTO.SecuritySettings.builder()
                .passwordMinLength(security.getPasswordMinLength() != null ? security.getPasswordMinLength() : DEFAULT_PASSWORD_MIN_LENGTH)
                .passwordRequireSpecialChar(security.getPasswordRequireSpecialChar() != null ? security.getPasswordRequireSpecialChar() : DEFAULT_REQUIRE_SPECIAL_CHAR)
                .sessionTimeoutMinutes(security.getSessionTimeoutMinutes() != null ? security.getSessionTimeoutMinutes() : DEFAULT_SESSION_TIMEOUT_MINUTES)
                .twoFactorAuthEnabled(security.getTwoFactorAuthEnabled() != null ? security.getTwoFactorAuthEnabled() : DEFAULT_TWO_FACTOR_ENABLED)
                .ipWhitelist(security.getIpWhitelist() != null ? new ArrayList<>(security.getIpWhitelist()) : new ArrayList<>())
                .build();

        final OrganizationSettingsDTO.ProjectSettings normalizedProject = OrganizationSettingsDTO.ProjectSettings.builder()
                .defaultVisibility(StringUtils.isNotBlank(project.getDefaultVisibility()) ? project.getDefaultVisibility() : DEFAULT_PROJECT_VISIBILITY)
                .allowPublicProjects(project.getAllowPublicProjects() != null ? project.getAllowPublicProjects() : DEFAULT_ALLOW_PUBLIC_PROJECTS)
                .maxProjects(project.getMaxProjects() != null ? project.getMaxProjects() : DEFAULT_MAX_PROJECTS)
                .maxMembersPerProject(project.getMaxMembersPerProject() != null ? project.getMaxMembersPerProject() : DEFAULT_MAX_MEMBERS)
                .storageLimitMb(project.getStorageLimitMb() != null ? project.getStorageLimitMb() : DEFAULT_STORAGE_LIMIT_MB)
                .build();

        final Map<String, Object> custom = settings.getCustom() != null ? new HashMap<>(settings.getCustom()) : new HashMap<>();

        return OrganizationSettingsDTO.builder()
                .notification(normalizedNotification)
                .security(normalizedSecurity)
                .project(normalizedProject)
                .custom(custom)
                .build();
    }

    private void validateSettings(final OrganizationSettingsDTO settings) {
        final Set<ConstraintViolation<OrganizationSettingsDTO>> violations = validator.validate(settings);
        if (!violations.isEmpty()) {
            final String message = violations.iterator().next().getMessage();
            throw new BusinessException(ResultCode.PARAM_ERROR, message);
        }
    }
}
