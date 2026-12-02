package com.tnbank.mobile.domain.model;

public final class TransferIntent {
    private final String id;
    private final String transactionId;
    private final String status;
    private final String destinationName;
    private final String destinationMasked;
    private final String destinationBankCode;
    private final String note;
    private final long amountMinor;
    private final boolean faceRequired;
    private final String verificationMode;
    private final String completedAt;

    public TransferIntent(String id, String transactionId, String status, String destinationName,
                          String destinationMasked, long amountMinor, boolean faceRequired,
                          String verificationMode, String completedAt,
                          String destinationBankCode, String note) {
        this.id = id; this.transactionId = transactionId; this.status = status;
        this.destinationName = destinationName; this.destinationMasked = destinationMasked;
        this.amountMinor = amountMinor; this.faceRequired = faceRequired;
        this.verificationMode = "SMART_OTP".equals(verificationMode) ? "SMART_OTP" : "OTP";
        this.completedAt = completedAt;
        this.destinationBankCode = destinationBankCode == null ? "" : destinationBankCode;
        this.note = note == null ? "" : note;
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
    public String getDestinationBankCode() { return destinationBankCode; }
    public String getNote() { return note; }
}
