package com.tnbank.mobile.domain.model;

public final class OtpChallenge {
    private final String challengeId;
    private final String purpose;
    private final String expiresAt;
    private final String resendAt;
    private final String demoCode;
    private final int attemptsRemaining;

    public OtpChallenge(String challengeId, String purpose, String expiresAt, String resendAt,
                        String demoCode, int attemptsRemaining) {
        this.challengeId = challengeId == null ? "" : challengeId;
        this.purpose = purpose == null ? "" : purpose;
        this.expiresAt = expiresAt == null ? "" : expiresAt;
        this.resendAt = resendAt == null ? "" : resendAt;
        this.demoCode = demoCode == null ? "" : demoCode;
        this.attemptsRemaining = attemptsRemaining;
    }

    public String getChallengeId() { return challengeId; }
    public String getPurpose() { return purpose; }
    public String getExpiresAt() { return expiresAt; }
    public String getResendAt() { return resendAt; }
    public String getDemoCode() { return demoCode; }
    public int getAttemptsRemaining() { return attemptsRemaining; }
}
