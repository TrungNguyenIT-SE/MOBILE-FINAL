package com.tnbank.mobile.domain.model;

public final class BiometricChallenge {
    private final String challengeId;
    private final String message;
    private final String expiresAt;

    public BiometricChallenge(String challengeId, String message, String expiresAt) {
        this.challengeId = challengeId;
        this.message = message;
        this.expiresAt = expiresAt;
    }

    public String getChallengeId() { return challengeId; }
    public String getMessage() { return message; }
    public String getExpiresAt() { return expiresAt; }
}
