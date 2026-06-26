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
    public Object auditWriteOperations(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Auditable auditable = signature.getMethod().getAnnotation(Auditable.class);

        LocalDateTime occurredAt = LocalDateTime.now();
        Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        Long organizationId = resolveOrganizationId(actorId);
        String actorType = actorId != null ? "USER" : "SYSTEM";
        String action = resolveAction(signature, auditable);
        String resourceType = resolveResourceType(signature, auditable);
        String resourceId = resolveResourceId();
        String payloadHash = computePayloadHash(joinPoint.getArgs());
        String ipAddress = resolveIpAddress();
        String userAgent = resolveUserAgent();

        try {
            Object result = joinPoint.proceed();
            persistAuditLog(buildAuditLog(
                    organizationId, actorId, actorType, action, resourceType, resourceId,
                    ipAddress, userAgent, payloadHash, "SUCCESS", null, occurredAt
            ));
            return result;
        } catch (Throwable ex) {
            persistAuditLog(buildAuditLog(
                    organizationId, actorId, actorType, action, resourceType, resourceId,
                    ipAddress, userAgent, payloadHash, "FAILURE", ex.getClass().getSimpleName(), occurredAt
            ));
            throw ex;
        }
    }

    private void persistAuditLog(AuditLog logRecord) {
        try {
            auditLogService.save(logRecord);
        } catch (Exception e) {
            // 审计写入失败不能影响主流程
            log.warn("写入审计日志失败: {}", e.getMessage());
        }
    }

    private AuditLog buildAuditLog(Long organizationId,
                                   Long actorId,
                                   String actorType,
                                   String action,
                                   String resourceType,
                                   String resourceId,
                                   String ipAddress,
                                   String userAgent,
                                   String payloadHash,
                                   String result,
                                   String errorCode,
                                   LocalDateTime occurredAt) {
        AuditLog auditLog = new AuditLog();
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

    private Long resolveOrganizationId(Long actorId) {
        if (actorId == null) {
            return null;
        }
        try {
            User user = userService.getById(actorId);
            return user != null ? user.getOrganizationId() : null;
        } catch (Exception e) {
            log.debug("解析organizationId失败, actorId={}, error={}", actorId, e.getMessage());
            return null;
        }
    }

    private String resolveAction(MethodSignature signature, Auditable auditable) {
        if (auditable != null && StringUtils.hasText(auditable.action())) {
            return auditable.action().trim().toUpperCase(Locale.ROOT);
        }

        HttpServletRequest request = currentRequest();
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

    private String resolveResourceType(MethodSignature signature, Auditable auditable) {
        if (auditable != null && StringUtils.hasText(auditable.resourceType())) {
            return auditable.resourceType().trim();
        }
        String controllerName = signature.getDeclaringType().getSimpleName();
        if (controllerName.endsWith("Controller")) {
            return controllerName.substring(0, controllerName.length() - "Controller".length());
        }
        return controllerName;
    }

    private String resolveResourceId() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        String uri = request.getRequestURI();
        if (!StringUtils.hasText(uri)) {
            return null;
        }
        String[] parts = uri.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (StringUtils.hasText(parts[i]) && isLikelyId(parts[i])) {
                return parts[i];
            }
        }
        return null;
    }

    private boolean isLikelyId(String token) {
        return token.matches("\\d+") || token.matches("[0-9a-fA-F\\-]{16,}");
    }

    private String resolveIpAddress() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : IpUtils.getClientIpAddress(request);
    }

    private String resolveUserAgent() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : request.getHeader("User-Agent");
    }

    private HttpServletRequest currentRequest() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        return attrs.getRequest();
    }

    private String computePayloadHash(Object[] args) {
        List<Object> serializableArgs = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null) {
                continue;
            }
            if (arg instanceof HttpServletRequest || arg instanceof jakarta.servlet.http.HttpServletResponse) {
                continue;
            }
            if (arg instanceof MultipartFile) {
                serializableArgs.add(((MultipartFile) arg).getOriginalFilename());
                continue;
            }
            serializableArgs.add(arg);
        }

        byte[] payloadBytes;
        try {
            payloadBytes = objectMapper.writeValueAsBytes(serializableArgs);
        } catch (JsonProcessingException e) {
            payloadBytes = Arrays.toString(serializableArgs.toArray()).getBytes(StandardCharsets.UTF_8);
        }

        return sha256Hex(payloadBytes);
    }

    private String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            log.warn("SHA-256算法不可用: {}", e.getMessage());
            return null;
        }
    }

    private String mapHttpMethodToAction(String method) {
        return switch (method.toUpperCase(Locale.ROOT)) {
            case "POST" -> "CREATE";
            case "PUT", "PATCH" -> "UPDATE";
            case "DELETE" -> "DELETE";
            default -> "WRITE";
        };
    }
}
