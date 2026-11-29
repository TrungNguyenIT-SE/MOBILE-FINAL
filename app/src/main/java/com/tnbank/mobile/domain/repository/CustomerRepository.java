package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.CustomerProfile;

import java.util.List;

public interface CustomerRepository {
    void loadProfile(ResultCallback<CustomerProfile> callback);
    void updateOwnProfile(String phone, String address, ResultCallback<CustomerProfile> callback);
    void loadAccounts(ResultCallback<List<BankAccount>> callback);
}
