package com.tnbank.mobile.ui.security;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.repository.SecurityRepository;

import java.io.File;

public final class SecurityViewModel extends ViewModel {
    private final SecurityRepository repository = AppContainer.getSecurityRepository();
    private final MutableLiveData<UiState<KycSubmission>> kycState = new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<OtpChallenge>> otpState = new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<Boolean>> verificationState = new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<KycSubmission>> getKycState() { return kycState; }
    public LiveData<UiState<OtpChallenge>> getOtpState() { return otpState; }
    public LiveData<UiState<Boolean>> getVerificationState() { return verificationState; }

    public void loadKyc() {
        kycState.setValue(UiState.loading());
        repository.getMyKyc(callback(kycState));
    }

    public void submitKyc(File file) {
        kycState.setValue(UiState.loading());
        repository.submitKyc(file, callback(kycState));
    }

    public void createOtp() {
        otpState.setValue(UiState.loading());
        repository.createOtp("EKYC_SUBMISSION", callback(otpState));
    }

    public void verifyOtp(String challengeId, String code) {
        verificationState.setValue(UiState.loading());
        repository.verifyOtp(challengeId, code, callback(verificationState));
    }

    private static <T> ResultCallback<T> callback(MutableLiveData<UiState<T>> state) {
        return new ResultCallback<T>() {
            @Override public void onSuccess(@NonNull T value) { state.setValue(UiState.success(value)); }
            @Override public void onError(@NonNull AppError error) { state.setValue(UiState.error(error)); }
        };
    }
}
