package com.promanage.api.controller;

import com.promanage.api.dto.request.RegisterRequest;
import com.promanage.api.dto.response.UserResponse;
import com.promanage.common.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 认证兼容控制器
 * <p>
 * 提供与前端和特定工具期望的路径相兼容的接口，重定向到标准的 API 路径逻辑
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@Tag(name = "认证兼容管理", description = "适配非标的认证接口路径，如没有 /api/v1 前缀的端点")
@RequiredArgsConstructor
public class AuthCompatController {

    private final AuthController authController;

    /**
     * 兼容性注册接口
     *
     * @param registerRequest 注册请求
     * @return 注册成功的用户信息
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册 (兼容接口)", description = "创建新用户账号")
    public Result<UserResponse> registerCompat(@Valid @RequestBody RegisterRequest registerRequest) {
        log.info("触发兼容性用户注册请求, username={}", registerRequest.getUsername());
        return authController.register(registerRequest);
    }
}
