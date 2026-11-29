package com.tnbank.mobile.ui.accounts;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.AccountDetail;
import com.tnbank.mobile.domain.model.TransactionPage;
import com.tnbank.mobile.domain.repository.AccountRepository;

import java.util.UUID;

public final class AccountDetailViewModel extends ViewModel {
    private final AccountRepository repository = AppContainer.getAccountRepository();
    private final MutableLiveData<UiState<AccountDetail>> detailState =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<TransactionPage>> historyState =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<Boolean>> mutationState =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<AccountDetail>> getDetailState() { return detailState; }
    public LiveData<UiState<TransactionPage>> getHistoryState() { return historyState; }
    public LiveData<UiState<Boolean>> getMutationState() { return mutationState; }

    public void loadAccount(String accountId) {
        detailState.setValue(UiState.loading());
        repository.loadAccount(accountId, callback(detailState));
    }

    public void loadHistory(String accountId, String type, String status, String from, String to,
                            String cursor) {
        historyState.setValue(UiState.loading());
        repository.loadTransactions(accountId, type, status, from, to, cursor, callback(historyState));
    }

    public void deposit(String accountId, long amountMinor) {
        mutationState.setValue(UiState.loading());
        repository.deposit(accountId, amountMinor, UUID.randomUUID().toString(), callback(mutationState));
    }

    public void withdraw(String accountId, long amountMinor) {
        mutationState.setValue(UiState.loading());
        repository.withdraw(accountId, amountMinor, UUID.randomUUID().toString(), callback(mutationState));
    }

    private static <T> ResultCallback<T> callback(MutableLiveData<UiState<T>> state) {
        return new ResultCallback<T>() {
            @Override public void onSuccess(@NonNull T value) { state.setValue(UiState.success(value)); }
            @Override public void onError(@NonNull AppError error) { state.setValue(UiState.error(error)); }
        };
    }
}
