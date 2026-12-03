package com.tnbank.mobile.domain.model;

import java.util.Collections;
import java.util.List;

public final class CustomerOverview {
    private final CustomerProfile profile;
    private final List<BankAccount> accounts;
    private final List<AccountTransaction> transactions;
    private final String email;
    private final UserStatus status;

    public CustomerOverview(
            CustomerProfile profile,
            List<BankAccount> accounts,
            List<AccountTransaction> transactions,
            String email,
            UserStatus status
    ) {
        this.profile = profile;
        this.accounts = accounts == null ? Collections.emptyList() : Collections.unmodifiableList(accounts);
        this.transactions = transactions == null ? Collections.emptyList() :
                Collections.unmodifiableList(transactions);
        this.email = email == null ? "" : email;
        this.status = status == null ? UserStatus.UNKNOWN : status;
    }

    public CustomerProfile getProfile() { return profile; }
    public List<BankAccount> getAccounts() { return accounts; }
    public List<AccountTransaction> getTransactions() { return transactions; }
    public String getEmail() { return email; }
    public UserStatus getStatus() { return status; }
}
