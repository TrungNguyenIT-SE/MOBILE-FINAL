package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.AccountDetail;
import com.tnbank.mobile.domain.model.TransactionPage;

import java.util.List;

public interface AccountRepository {
    void loadAccount(String accountId, ResultCallback<AccountDetail> callback);
    void loadTransactions(String accountId, String type, String status, String from, String to,
                          String cursor, ResultCallback<TransactionPage> callback);
    void deposit(String accountId, long amountMinor, String requestId,
                 ResultCallback<Boolean> callback);
    void withdraw(String accountId, long amountMinor, String requestId,
                  ResultCallback<Boolean> callback);
    void openAdditionalAccounts(List<String> accountTypes, String challengeId,
                                ResultCallback<Boolean> callback);
    void createSavingsPolicy(int annualInterestBps, String effectiveFrom, String requestId,
                             ResultCallback<Boolean> callback);
}
