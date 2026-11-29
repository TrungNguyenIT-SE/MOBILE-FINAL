package com.tnbank.mobile.domain.model;

public final class AccountDetail {
    private final BankAccount account;
    private final int annualInterestBps;
    private final String interestEffectiveFrom;
    private final long estimatedMonthlyProfitMinor;
    private final long outstandingPrincipalMinor;
    private final long scheduledPaymentMinor;
    private final String paymentFrequency;
    private final String nextDueDate;

    public AccountDetail(BankAccount account, int annualInterestBps, String interestEffectiveFrom,
                         long estimatedMonthlyProfitMinor, long outstandingPrincipalMinor,
                         long scheduledPaymentMinor, String paymentFrequency, String nextDueDate) {
        this.account = account;
        this.annualInterestBps = annualInterestBps;
        this.interestEffectiveFrom = safe(interestEffectiveFrom);
        this.estimatedMonthlyProfitMinor = estimatedMonthlyProfitMinor;
        this.outstandingPrincipalMinor = outstandingPrincipalMinor;
        this.scheduledPaymentMinor = scheduledPaymentMinor;
        this.paymentFrequency = safe(paymentFrequency);
        this.nextDueDate = safe(nextDueDate);
    }

    public BankAccount getAccount() { return account; }
    public int getAnnualInterestBps() { return annualInterestBps; }
    public String getInterestEffectiveFrom() { return interestEffectiveFrom; }
    public long getEstimatedMonthlyProfitMinor() { return estimatedMonthlyProfitMinor; }
    public long getOutstandingPrincipalMinor() { return outstandingPrincipalMinor; }
    public long getScheduledPaymentMinor() { return scheduledPaymentMinor; }
    public String getPaymentFrequency() { return paymentFrequency; }
    public String getNextDueDate() { return nextDueDate; }

    private static String safe(String value) { return value == null ? "" : value; }
}
