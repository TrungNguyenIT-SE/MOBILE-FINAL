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
import com.tnbank.mobile.domain.model.SmartOtpStatus;
import com.tnbank.mobile.domain.repository.CustomerRepository;
import com.tnbank.mobile.domain.repository.SecurityRepository;

public final class CustomerProfileViewModel extends ViewModel {
    private final CustomerRepository repository = AppContainer.getCustomerRepository();
    private final SecurityRepository securityRepository = AppContainer.getSecurityRepository();
    private final MutableLiveData<UiState<CustomerProfile>> state =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<SmartOtpStatus>> smartOtpState =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<CustomerProfile>> getState() { return state; }
    public LiveData<UiState<SmartOtpStatus>> getSmartOtpState() { return smartOtpState; }

    public void load() {
        state.setValue(UiState.loading());
        repository.loadProfile(callback());
    }

    public void update(String phone, String address) {
        state.setValue(UiState.loading());
        repository.updateOwnProfile(phone, address, callback());
    }

    public void loadSmartOtp() {
        smartOtpState.setValue(UiState.loading());
        securityRepository.getSmartOtpStatus(smartOtpCallback());
    }

    public void configureSmartOtp(String pin) {
        smartOtpState.setValue(UiState.loading());
        securityRepository.configureSmartOtp(pin, smartOtpCallback());
    }

    public void setSmartOtpEnabled(boolean enabled) {
        smartOtpState.setValue(UiState.loading());
        securityRepository.setSmartOtpEnabled(enabled, smartOtpCallback());
    }

    private ResultCallback<SmartOtpStatus> smartOtpCallback() {
        return new ResultCallback<SmartOtpStatus>() {
            @Override public void onSuccess(@NonNull SmartOtpStatus value) {
                smartOtpState.postValue(UiState.success(value));
            }
            @Override public void onError(@NonNull AppError error) {
                smartOtpState.postValue(UiState.error(error));
            }
        };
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
