package com.tnbank.mobile.ui.customer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.CustomerHomeData;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.repository.CustomerRepository;

import java.util.List;

public final class CustomerDashboardViewModel extends ViewModel {
    private final CustomerRepository repository = AppContainer.getCustomerRepository();
    private final MutableLiveData<UiState<CustomerHomeData>> state =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<CustomerHomeData>> getState() { return state; }

    public void load() {
        state.setValue(UiState.loading());
        repository.loadProfile(new ResultCallback<CustomerProfile>() {
            @Override public void onSuccess(@NonNull CustomerProfile profile) {
                loadAccounts(profile);
            }

            @Override public void onError(@NonNull AppError error) {
                state.postValue(UiState.error(error));
            }
        });
    }

    private void loadAccounts(CustomerProfile profile) {
        repository.loadAccounts(new ResultCallback<List<BankAccount>>() {
            @Override public void onSuccess(@NonNull List<BankAccount> accounts) {
                state.postValue(UiState.success(new CustomerHomeData(profile, accounts)));
            }

            @Override public void onError(@NonNull AppError error) {
                state.postValue(UiState.error(error));
            }
        });
    }
}
