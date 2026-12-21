package com.seanfulton.MythKeeper.common.exception;

/** The caller is doing something too often; answered with 429. */
public class TooManyRequestsException
        extends RuntimeException {

    /** Seconds until it may be tried again, for the Retry-After header; null when not known. */
    private final Long retryAfterSeconds;

    public TooManyRequestsException(String message) {
        this(message, null);
    }

    public TooManyRequestsException(String message, Long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

}
