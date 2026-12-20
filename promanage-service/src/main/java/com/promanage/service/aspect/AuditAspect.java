package com.promanage.service.aspect;

import com.promanage.common.audit.Auditable;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.entity.User;
import com.promanage.common.util.IpUtils;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.AuditLog;
import com.promanage.service.IAuditLogService;
import com.promanage.service.IUserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 审计切面：统一记录写操作
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final IAuditLogService auditLogService;
    private final IUserService userService;
    private final ObjectMapper objectMapper;

    @Around(
            "@annotation(com.promanage.common.audit.Auditable) || " +
            "(within(com.promanage.api.controller..*) && (" +
            "@annotation(org.springframework.web.bind.annotation.PostMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PutMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PatchMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.DeleteMapping)" +
            "))"
    )
    public Object auditWriteOperations(final ProceedingJoinPoint joinPoint) throws Throwable {
        final MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        final Auditable auditable = signature.getMethod().getAnnotation(Auditable.class);

        final LocalDateTime occurredAt = LocalDateTime.now();
        final Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        final Long organizationId = resolveOrganizationId(actorId);
        final String actorType = actorId != null ? "USER" : "SYSTEM";
        final String action = resolveAction(signature, auditable);
        final String resourceType = resolveResourceType(signature, auditable);
        final String resourceId = resolveResourceId();
        final String payloadHash = computePayloadHash(joinPoint.getArgs());
        final String ipAddress = resolveIpAddress();
        final String userAgent = resolveUserAgent();

        try {
            final Object result = joinPoint.proceed();
            persistAuditLog(buildAuditLog(
                    organizationId, actorId, actorType, action, resourceType, resourceId,
                    ipAddress, userAgent, payloadHash, "SUCCESS", null, occurredAt
            ));
            return result;
        } catch (Throwable ex) { // NOPMD AvoidCatchingThrowable —— 审计切面须记录所有失败并原样重抛，不吞异常
            persistAuditLog(buildAuditLog(
                    organizationId, actorId, actorType, action, resourceType, resourceId,
                    ipAddress, userAgent, payloadHash, "FAILURE", ex.getClass().getSimpleName(), occurredAt
            ));
            throw ex;
        }
    }

    private void persistAuditLog(final AuditLog logRecord) {
        try {
            auditLogService.save(logRecord);
        } catch (Exception e) {
            // 审计写入失败不能影响主流程
            log.warn("写入审计日志失败: {}", e.getMessage());
        }
    }

    private AuditLog buildAuditLog(final Long organizationId,
                                   final Long actorId,
                                   final String actorType,
                                   final String action,
                                   final String resourceType,
                                   final String resourceId,
                                   final String ipAddress,
                                   final String userAgent,
                                   final String payloadHash,
                                   final String result,
                                   final String errorCode,
                                   final LocalDateTime occurredAt) {
        final AuditLog auditLog = new AuditLog();
        auditLog.setOrganizationId(organizationId);
        auditLog.setActorId(actorId);
        auditLog.setActorType(actorType);
        auditLog.setAction(action);
        auditLog.setResourceType(resourceType);
        auditLog.setResourceId(resourceId);
        auditLog.setIpAddress(ipAddress);
        auditLog.setUserAgent(userAgent);
        auditLog.setPayloadHash(payloadHash);
        auditLog.setResult(result);
        auditLog.setErrorCode(errorCode);
        auditLog.setOccurredAt(occurredAt);
        return auditLog;
    }

    private Long resolveOrganizationId(final Long actorId) {
        if (actorId == null) {
            return null;
        }
        try {
            final User user = userService.getById(actorId);
            return user != null ? user.getOrganizationId() : null;
        } catch (Exception e) {
            log.debug("解析organizationId失败, actorId={}, error={}", actorId, e.getMessage());
            return null;
        }
    }

    private String resolveAction(final MethodSignature signature, final Auditable auditable) {
        if (auditable != null && StringUtils.hasText(auditable.action())) {
            return auditable.action().trim().toUpperCase(Locale.ROOT);
        }

        final HttpServletRequest request = currentRequest();
        if (request != null && StringUtils.hasText(request.getMethod())) {
            return mapHttpMethodToAction(request.getMethod());
        }

        if (signature.getMethod().isAnnotationPresent(PostMapping.class)) {
            return "CREATE";
        }
        if (signature.getMethod().isAnnotationPresent(PutMapping.class) ||
                signature.getMethod().isAnnotationPresent(PatchMapping.class)) {
            return "UPDATE";
        }
        if (signature.getMethod().isAnnotationPresent(DeleteMapping.class)) {
            return "DELETE";
        }
        return "WRITE";
    }

    private String resolveResourceType(final MethodSignature signature, final Auditable auditable) {
        if (auditable != null && StringUtils.hasText(auditable.resourceType())) {
            return auditable.resourceType().trim();
        }
        final String controllerName = signature.getDeclaringType().getSimpleName();
        if (controllerName.endsWith("Controller")) {
            return controllerName.substring(0, controllerName.length() - "Controller".length());
        }
        return controllerName;
    }

    private String resolveResourceId() {
        final HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        final String uri = request.getRequestURI();
        if (!StringUtils.hasText(uri)) {
            return null;
        }
        final String[] parts = uri.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (StringUtils.hasText(parts[i]) && isLikelyId(parts[i])) {
                return parts[i];
            }
        }
        return null;
    }

    private boolean isLikelyId(final String token) {
        return token.matches("\\d+") || token.matches("[0-9a-fA-F\\-]{16,}");
    }

    private String resolveIpAddress() {
        final HttpServletRequest request = currentRequest();
        return request == null ? null : IpUtils.getClientIpAddress(request);
    }

    private String resolveUserAgent() {
        final HttpServletRequest request = currentRequest();
        return request == null ? null : request.getHeader("User-Agent");
    }

    private HttpServletRequest currentRequest() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        return attrs.getRequest();
    }

    private String computePayloadHash(final Object... args) {
        final List<Object> serializableArgs = Arrays.stream(args)
                .filter(Objects::nonNull)
                .filter(arg -> !(arg instanceof HttpServletRequest)
                        && !(arg instanceof jakarta.servlet.http.HttpServletResponse))
                .map(arg -> arg instanceof MultipartFile mf ? (Object) mf.getOriginalFilename() : arg)
                .collect(Collectors.toList());

        byte[] payloadBytes;
        try {
            payloadBytes = objectMapper.writeValueAsBytes(serializableArgs);
        } catch (JsonProcessingException e) {
            payloadBytes = Arrays.toString(serializableArgs.toArray()).getBytes(StandardCharsets.UTF_8);
        }

        return sha256Hex(payloadBytes);
    }

    private String sha256Hex(final byte[] data) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[] hash = digest.digest(data);
            final StringBuilder sb = new StringBuilder(hash.length * 2);
            for (final byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            log.warn("SHA-256算法不可用: {}", e.getMessage());
            return null;
        }
    }

    private String mapHttpMethodToAction(final String method) {
        return switch (method.toUpperCase(Locale.ROOT)) {
            case "POST" -> "CREATE";
            case "PUT", "PATCH" -> "UPDATE";
            case "DELETE" -> "DELETE";
            default -> "WRITE";
        };
    }
}
