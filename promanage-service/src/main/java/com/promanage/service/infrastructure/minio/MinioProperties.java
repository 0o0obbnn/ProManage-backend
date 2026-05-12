package com.promanage.service.infrastructure.minio;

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

    /** Access key (username) for MinIO. */
    private String accessKey = "minioadmin";

    /** Secret key (password) for MinIO. */
    private String secretKey = "minioadmin";

    /** Bucket name for document storage. */
    private String bucket = "promanage";

    /** Presigned URL expiration in minutes. */
    private int presignedUrlExpiryMinutes = 60;
}
