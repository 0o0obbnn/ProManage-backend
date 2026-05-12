package com.promanage.service.infrastructure.minio;

/**
 * Exception thrown when a MinIO operation fails.
 * Wraps the underlying SDK exception with a descriptive message.
 */
public class MinioException extends RuntimeException {

    public MinioException(String message, Throwable cause) {
        super(message, cause);
    }
}
