package com.tnbank.mobile.domain.model;

import java.util.Collections;
import java.util.List;

public final class CustomerHomeData {
    private final CustomerProfile profile;
    private final List<BankAccount> accounts;

    public CustomerHomeData(CustomerProfile profile, List<BankAccount> accounts) {
        this.profile = profile;
        this.accounts = accounts == null ? Collections.emptyList() : Collections.unmodifiableList(accounts);
    }

    public CustomerProfile getProfile() { return profile; }
    public List<BankAccount> getAccounts() { return accounts; }
}
