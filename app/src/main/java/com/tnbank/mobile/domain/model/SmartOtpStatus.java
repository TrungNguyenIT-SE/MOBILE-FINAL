package com.tnbank.mobile.domain.model;

public final class SmartOtpStatus {
    private final boolean configured;
    private final boolean enabled;

    public SmartOtpStatus(boolean configured, boolean enabled) {
        this.configured = configured;
        this.enabled = enabled;
    }

    public boolean isConfigured() { return configured; }
    public boolean isEnabled() { return enabled; }
}
