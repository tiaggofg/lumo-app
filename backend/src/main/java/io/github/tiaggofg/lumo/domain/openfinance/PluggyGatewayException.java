package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainException;

public final class PluggyGatewayException extends DomainException {

    private final int httpStatus;
    private final Integer retryAfterSeconds;

    public PluggyGatewayException(int httpStatus, String message) {
        this(httpStatus, message, null, null);
    }

    public PluggyGatewayException(int httpStatus, String message, Integer retryAfterSeconds) {
        this(httpStatus, message, retryAfterSeconds, null);
    }

    public PluggyGatewayException(int httpStatus, String message, Throwable cause) {
        this(httpStatus, message, null, cause);
    }

    public PluggyGatewayException(int httpStatus, String message, Integer retryAfterSeconds, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
