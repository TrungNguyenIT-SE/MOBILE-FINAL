package com.tnbank.mobile.domain.model;

public final class AccountTransaction {
    private final String id;
    private final String type;
    private final long amountMinor;
    private final String currency;
    private final String status;
    private final String createdAt;
    private final long balanceAfterMinor;
    private final String direction;
    private final String counterpartyName;
    private final String counterpartyAccountMasked;
    private final String note;

    public AccountTransaction(String id, String type, long amountMinor, String currency,
                              String status, String createdAt, long balanceAfterMinor,
                              String direction, String counterpartyName,
                              String counterpartyAccountMasked, String note) {
        this.id = safe(id);
        this.type = safe(type);
        this.amountMinor = amountMinor;
        this.currency = safe(currency);
        this.status = safe(status);
        this.createdAt = safe(createdAt);
        this.balanceAfterMinor = balanceAfterMinor;
        this.direction = safe(direction);
        this.counterpartyName = safe(counterpartyName);
        this.counterpartyAccountMasked = safe(counterpartyAccountMasked);
        this.note = safe(note);
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public long getAmountMinor() { return amountMinor; }
    public String getCurrency() { return currency; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
    public long getBalanceAfterMinor() { return balanceAfterMinor; }
    public String getDirection() { return direction; }
    public String getCounterpartyName() { return counterpartyName; }
    public String getCounterpartyAccountMasked() { return counterpartyAccountMasked; }
    public String getNote() { return note; }

    private static String safe(String value) { return value == null ? "" : value; }
}
