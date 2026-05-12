package com.promanage.service.infrastructure.minio;

import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
    public MinioClient minioClient(MinioProperties properties) {
        log.info("Configuring MinIO client, endpoint={}, bucket={}",
                properties.getEndpoint(), properties.getBucket());

        return MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }

    @Bean
    public MinioService minioService(MinioClient minioClient, MinioProperties properties) {
        MinioService service = new MinioService(
                minioClient,
                properties.getBucket(),
                properties.getPresignedUrlExpiryMinutes()
        );
        service.ensureBucketExists();
        return service;
    }
}
