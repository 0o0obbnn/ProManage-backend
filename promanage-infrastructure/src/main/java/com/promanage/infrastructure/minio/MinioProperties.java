package com.promanage.infrastructure.minio;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO connection and bucket configuration properties.
 * <p>
 * Bound to the {@code minio} prefix in application YAML.
 * </p>
 */
@Data
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    /** Whether MinIO integration is enabled. */
    private boolean enabled = false;

    /** MinIO server endpoint, e.g. {@code http://localhost:9000}. */
    private String endpoint = "http://localhost:9000";

    /**
     * Access key (username) for MinIO.
     * #12 修复: 默认值由 "minioadmin" 改为空 —— 依赖默认值等于未鉴权访问；
     * minio.enabled=true 时必须显式配置（MinioConfig 启动校验 fail-fast）。
     */
    private String accessKey = "";

    /**
     * Secret key (password) for MinIO.
     * #12 修复: 同 accessKey，默认空，强制显式配置。
     */
    private String secretKey = "";

    /** Bucket name for document storage. */
    private String bucket = "promanage";

    /** Presigned URL expiration in minutes. */
    private int presignedUrlExpiryMinutes = 60;
}
