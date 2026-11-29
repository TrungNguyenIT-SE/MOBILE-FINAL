package com.tnbank.mobile.domain.model;

public final class AccountTransaction {
    private final String id;
    private final String type;
    private final long amountMinor;
    private final String currency;
    private final String status;
    private final String createdAt;
    private final long balanceAfterMinor;

    public AccountTransaction(String id, String type, long amountMinor, String currency,
                              String status, String createdAt, long balanceAfterMinor) {
        this.id = safe(id);
        this.type = safe(type);
        this.amountMinor = amountMinor;
        this.currency = safe(currency);
        this.status = safe(status);
        this.createdAt = safe(createdAt);
        this.balanceAfterMinor = balanceAfterMinor;
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public long getAmountMinor() { return amountMinor; }
    public String getCurrency() { return currency; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
    public long getBalanceAfterMinor() { return balanceAfterMinor; }

    private static String safe(String value) { return value == null ? "" : value; }
}
