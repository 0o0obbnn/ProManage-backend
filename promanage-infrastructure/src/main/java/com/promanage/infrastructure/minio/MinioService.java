package com.promanage.infrastructure.minio;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * MinIO object storage service.
 * <p>
 * Wraps the MinIO Java SDK to provide upload, presigned URL generation,
 * and delete operations. Only activated when {@code minio.enabled=true}.
 * </p>
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "minio.enabled", havingValue = "true")
public class MinioService {

    private final MinioClient minioClient;
    private final String bucketName;
    private final int presignedUrlExpiryMinutes;

    public MinioService(final MinioClient minioClient,
                        final String bucketName,
                        final int presignedUrlExpiryMinutes) {
        this.minioClient = minioClient;
        this.bucketName = bucketName;
        this.presignedUrlExpiryMinutes = presignedUrlExpiryMinutes;
    }

    /**
     * Upload a file and return the generated object key.
     *
     * @param inputStream file content stream
     * @param size        content length in bytes (-1 if unknown)
     * @param contentType MIME type of the content
     * @return the object key under which the file was stored
     */
    public String upload(final InputStream inputStream, final long size, final String contentType) {
        final String objectKey = generateObjectKey();
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .stream(inputStream, size, -1)
                            .contentType(contentType)
                            .build()
            );
            log.info("File uploaded to MinIO, objectKey={}, bucket={}", objectKey, bucketName);
            return objectKey;
        } catch (Exception e) {
            log.error("Failed to upload file to MinIO, objectKey={}", objectKey, e);
            throw new MinioException("MinIO upload failed", e);
        }
    }

    /**
     * Generate a presigned GET URL for temporary access.
     *
     * @param objectKey the stored object key
     * @return a presigned URL string with limited-time access
     */
    public String generatePresignedGetUrl(final String objectKey) {
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(objectKey)
                            .expiry(presignedUrlExpiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to generate presigned URL, objectKey={}", objectKey, e);
            throw new MinioException("MinIO presigned URL generation failed", e);
        }
    }

    /**
     * Delete an object from the bucket.
     *
     * @param objectKey the stored object key
     */
    public void delete(final String objectKey) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build()
            );
            log.info("File deleted from MinIO, objectKey={}", objectKey);
        } catch (Exception e) {
            log.error("Failed to delete file from MinIO, objectKey={}", objectKey, e);
            throw new MinioException("MinIO delete failed", e);
        }
    }

    /**
     * Ensure the configured bucket exists, creating it if necessary.
     */
    public void ensureBucketExists() {
        try {
            final boolean found = minioClient.bucketExists(
                    io.minio.BucketExistsArgs.builder()
                            .bucket(bucketName)
                            .build()
            );
            if (!found) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder()
                                .bucket(bucketName)
                                .build()
                );
                log.info("Created MinIO bucket: {}", bucketName);
            }
        } catch (Exception e) {
            log.error("Failed to check/create MinIO bucket: {}", bucketName, e);
            throw new MinioException("MinIO bucket initialization failed", e);
        }
    }

    private String generateObjectKey() {
        return "docs/" + UUID.randomUUID();
    }
}
