package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.result.PageResult;
import com.promanage.common.entity.User;
import com.promanage.common.enums.UserStatus;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IOrganizationService;
import com.promanage.service.IUserService;
import com.promanage.dto.OrganizationMemberDTO;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/organizations")
@RequiredArgsConstructor
@Tag(name = "组织后台管理", description = "供系统管理员使用的组织管理接口")
public class OrganizationAdminController {

    private final IOrganizationService organizationService;
    private final IUserService userService;

    @Data
    public static class OrganizationMemberCompatDTO {
        private Long id;
        private String username;
        private String realName;
        private String email;
        private List<String> roleCodes;
        private String status; // 'ENABLED' | 'DISABLED'
        private String lastLoginTime;
    }

    @Data
    public static class UpdateStatusRequest {
        private String status; // 'ENABLED' | 'DISABLED'
    }

    @GetMapping("/{orgId}/members")
    @PreAuthorize("hasAuthority('org:view')")
    @Operation(summary = "获取组织成员列表")
    public Result<PageResult<OrganizationMemberCompatDTO>> getOrganizationMembers(
            @PathVariable final Long orgId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize,
            @RequestParam(required = false) final String keyword,
            @RequestParam(required = false) final String status) {

        log.info("管理端获取组织成员列表, orgId={}, page={}, pageSize={}, keyword={}, status={}", orgId, page, pageSize, keyword, status);
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        final PageResult<OrganizationMemberDTO> members = organizationService.listOrganizationMembers(orgId, currentUserId, page, pageSize);

        final List<OrganizationMemberCompatDTO> compatList = members.getList().stream()
                .map(m -> {
                    final OrganizationMemberCompatDTO compat = new OrganizationMemberCompatDTO();
                    compat.setId(m.getId());
                    compat.setUsername(m.getUsername());
                    compat.setRealName(m.getRealName());
                    compat.setEmail(m.getEmail());
                    compat.setStatus(m.getStatus() == UserStatus.ACTIVE ? "ENABLED" : "DISABLED");
                    compat.setLastLoginTime(m.getLastLoginTime() != null ? m.getLastLoginTime().toString() : null);

                    final List<String> roles = new java.util.ArrayList<>();
                    if ("admin".equalsIgnoreCase(m.getUsername())) {
                        roles.add("SUPER_ADMIN");
                        roles.add("ADMIN");
                    } else {
                        roles.add("MEMBER");
                    }
                    compat.setRoleCodes(roles);
                    return compat;
                })
                .collect(Collectors.toList());

        final PageResult<OrganizationMemberCompatDTO> result = PageResult.<OrganizationMemberCompatDTO>builder()
                .items(compatList)
                .total(members.getTotal())
                .page(members.getPage())
                .size(members.getSize())
                .build();

        return Result.success(result);
    }

    @PutMapping("/{orgId}/members/{userId}/status")
    @PreAuthorize("hasAuthority('org:update')")
    @Operation(summary = "修改组织成员状态")
    public Result<java.util.Map<String, Boolean>> updateOrganizationMemberStatus(
            @PathVariable final Long orgId,
            @PathVariable final Long userId,
            @RequestBody final UpdateStatusRequest request) {

        log.info("修改组织成员状态, orgId={}, userId={}, targetStatus={}", orgId, userId, request.getStatus());

        final Integer statusCode = "ENABLED".equalsIgnoreCase(request.getStatus()) ? 1 : 0;
        userService.updateStatus(userId, statusCode);

        final java.util.Map<String, Boolean> response = new java.util.HashMap<>();
        response.put("success", true);
        return Result.success(response);
    }
}
