package com.promanage.infrastructure.minio;

import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * MinIO configuration.
 * <p>
 * Activated only when {@code minio.enabled=true}. Reads connection properties
 * and builds the {@link MinioClient}, then ensures the target bucket exists.
 * </p>
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "minio.enabled", havingValue = "true")
public class MinioConfig {

    @Bean
    public MinioClient minioClient(final MinioProperties properties) {
        log.info("Configuring MinIO client, endpoint={}, bucket={}",
                properties.getEndpoint(), properties.getBucket());

        // #12 修复: 凭据默认值已移除，enabled=true 时未显式配置则 fail-fast（启动期 JWT 强度校验同款风格）
        if (!StringUtils.hasText(properties.getAccessKey()) || !StringUtils.hasText(properties.getSecretKey())) {
            throw new IllegalStateException(
                    "minio.enabled=true 时必须显式配置 minio.access-key 与 minio.secret-key（默认凭据已移除）");
        }

        return MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }

    @Bean
    public MinioService minioService(final MinioClient minioClient, final MinioProperties properties) {
        final MinioService service = new MinioService(
                minioClient,
                properties.getBucket(),
                properties.getPresignedUrlExpiryMinutes()
        );
        service.ensureBucketExists();
        return service;
    }
}
