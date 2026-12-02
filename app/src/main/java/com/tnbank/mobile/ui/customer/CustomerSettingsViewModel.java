package com.tnbank.mobile.ui.customer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.SmartOtpStatus;
import com.tnbank.mobile.domain.repository.SecurityRepository;

public final class CustomerSettingsViewModel extends ViewModel {
    private final SecurityRepository repository = AppContainer.getSecurityRepository();
    private final MutableLiveData<UiState<SmartOtpStatus>> state =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<SmartOtpStatus>> getState() { return state; }

    public void load() {
        state.setValue(UiState.loading());
        repository.getSmartOtpStatus(callback());
    }

    public void configureSmartOtp(String pin) {
        state.setValue(UiState.loading());
        repository.configureSmartOtp(pin, callback());
    }

    public void setSmartOtpEnabled(boolean enabled) {
        state.setValue(UiState.loading());
        repository.setSmartOtpEnabled(enabled, callback());
    }

    private ResultCallback<SmartOtpStatus> callback() {
        return new ResultCallback<SmartOtpStatus>() {
            @Override public void onSuccess(@NonNull SmartOtpStatus value) {
                state.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                state.postValue(UiState.error(error));
            }
        };
    }
}
