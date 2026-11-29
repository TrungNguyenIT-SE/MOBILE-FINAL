package com.tnbank.mobile.domain.model;

public final class Beneficiary {
    private final String id;
    private final String kind;
    private final String bankCode;
    private final String accountNumber;
    private final String displayName;

    public Beneficiary(String id, String kind, String bankCode, String accountNumber, String displayName) {
        this.id = id;
        this.kind = kind;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.displayName = displayName;
    }

    public String getId() { return id; }
    public String getKind() { return kind; }
    public String getBankCode() { return bankCode; }
    public String getAccountNumber() { return accountNumber; }
    public String getDisplayName() { return displayName; }
    @Override public String toString() { return displayName + " • " + bankCode + " • " + accountNumber; }
}
