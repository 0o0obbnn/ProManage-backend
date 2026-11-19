package com.promanage.common.exception;

import lombok.Getter;

/**
 * Rate Limit Exceeded Exception
 * <p>
 * Thrown when a client exceeds the configured rate limit for an endpoint.
 * Contains the retry-after duration in seconds.
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Getter
public class RateLimitExceededException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final long retryAfterSeconds;

    /**
     * Construct a new rate limit exceeded exception
     *
     * @param message          Error message
     * @param retryAfterSeconds Seconds until the client can retry
     */
    public RateLimitExceededException(final String message, final long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /**
     * Construct a new rate limit exceeded exception with default message
     *
     * @param retryAfterSeconds Seconds until the client can retry
     */
    public RateLimitExceededException(final long retryAfterSeconds) {
        this("Too many requests. Please try again later.", retryAfterSeconds);
    }
}
