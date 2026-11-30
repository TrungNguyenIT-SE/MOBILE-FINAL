package com.tnbank.mobile.domain.model;

public final class TransferIntent {
    private final String id;
    private final String transactionId;
    private final String status;
    private final String destinationName;
    private final String destinationMasked;
    private final long amountMinor;
    private final boolean faceRequired;
    private final String verificationMode;
    private final String completedAt;

    public TransferIntent(String id, String transactionId, String status, String destinationName,
                          String destinationMasked, long amountMinor, boolean faceRequired,
                          String verificationMode, String completedAt) {
        this.id = id; this.transactionId = transactionId; this.status = status;
        this.destinationName = destinationName; this.destinationMasked = destinationMasked;
        this.amountMinor = amountMinor; this.faceRequired = faceRequired;
        this.verificationMode = "SMART_OTP".equals(verificationMode) ? "SMART_OTP" : "OTP";
        this.completedAt = completedAt;
    }
    public String getId() { return id; }
    public String getTransactionId() { return transactionId; }
    public String getStatus() { return status; }
    public String getDestinationName() { return destinationName; }
    public String getDestinationMasked() { return destinationMasked; }
    public long getAmountMinor() { return amountMinor; }
    public boolean isFaceRequired() { return faceRequired; }
    public String getVerificationMode() { return verificationMode; }
    public String getCompletedAt() { return completedAt; }
}
