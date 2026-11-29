package com.tnbank.mobile.ui.customer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.repository.CustomerRepository;

public final class CustomerProfileViewModel extends ViewModel {
    private final CustomerRepository repository = AppContainer.getCustomerRepository();
    private final MutableLiveData<UiState<CustomerProfile>> state =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<CustomerProfile>> getState() { return state; }

    public void load() {
        state.setValue(UiState.loading());
        repository.loadProfile(callback());
    }

    public void update(String phone, String address) {
        state.setValue(UiState.loading());
        repository.updateOwnProfile(phone, address, callback());
    }

    private ResultCallback<CustomerProfile> callback() {
        return new ResultCallback<CustomerProfile>() {
            @Override public void onSuccess(@NonNull CustomerProfile value) {
                state.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                state.postValue(UiState.error(error));
            }
        };
    }
}
