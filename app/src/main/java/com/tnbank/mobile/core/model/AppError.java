package com.tnbank.mobile.core.model;

import java.util.Objects;

public final class AppError {
    private final String code;
    private final String userMessage;
    private final String technicalMessage;
    private final boolean retryable;

    public AppError(
            String code,
            String userMessage,
            String technicalMessage,
            boolean retryable
    ) {
        this.code = Objects.requireNonNull(code, "code");
        this.userMessage = Objects.requireNonNull(userMessage, "userMessage");
        this.technicalMessage = technicalMessage == null ? "" : technicalMessage;
        this.retryable = retryable;
    }

    public String getCode() {
        return code;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public String getTechnicalMessage() {
        return technicalMessage;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
