package com.tnbank.mobile.domain.model;

public final class BankAccount {
    private final String id;
    private final String accountNumber;
    private final String type;
    private final String currency;
    private final String status;
    private final long balanceMinor;

    public BankAccount(
            String id,
            String accountNumber,
            String type,
            String currency,
            String status,
            long balanceMinor
    ) {
        this.id = safe(id);
        this.accountNumber = safe(accountNumber);
        this.type = safe(type);
        this.currency = safe(currency);
        this.status = safe(status);
        this.balanceMinor = balanceMinor;
    }

    private static String safe(String value) { return value == null ? "" : value; }

    public String getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getType() { return type; }
    public String getCurrency() { return currency; }
    public String getStatus() { return status; }
    public long getBalanceMinor() { return balanceMinor; }

    public BankAccount withBalance(long newBalanceMinor) {
        return new BankAccount(id, accountNumber, type, currency, status, newBalanceMinor);
    }
}
