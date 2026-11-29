package com.tnbank.mobile.ui.accounts;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.repository.AccountRepository;

import java.util.UUID;

public final class SavingsPolicyViewModel extends ViewModel {
    private final AccountRepository repository = AppContainer.getAccountRepository();
    private final MutableLiveData<UiState<Boolean>> state = new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<Boolean>> getState() { return state; }

    public void createPolicy(int annualInterestBps, String effectiveFrom) {
        state.setValue(UiState.loading());
        repository.createSavingsPolicy(annualInterestBps, effectiveFrom, UUID.randomUUID().toString(),
                new ResultCallback<Boolean>() {
                    @Override public void onSuccess(@NonNull Boolean value) {
                        state.setValue(UiState.success(value));
                    }
                    @Override public void onError(@NonNull AppError error) {
                        state.setValue(UiState.error(error));
                    }
                });
    }
}
