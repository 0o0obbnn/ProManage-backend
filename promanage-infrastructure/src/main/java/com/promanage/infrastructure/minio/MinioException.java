package com.promanage.infrastructure.minio;

/**
 * Exception thrown when a MinIO operation fails.
 * Wraps the underlying SDK exception with a descriptive message.
 */
public class MinioException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MinioException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
