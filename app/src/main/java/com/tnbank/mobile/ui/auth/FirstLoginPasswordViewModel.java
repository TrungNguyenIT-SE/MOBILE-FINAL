package com.tnbank.mobile.ui.auth;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.UserSession;

public final class FirstLoginPasswordViewModel extends ViewModel {
    private final MutableLiveData<UiState<UserSession>> state = new MutableLiveData<>(UiState.idle());
    public LiveData<UiState<UserSession>> getState() { return state; }

    public void changePassword(String password) {
        state.setValue(UiState.loading());
        AppContainer.getSecurityRepository().completeInitialPasswordChange(password,
                new ResultCallback<Boolean>() {
                    @Override public void onSuccess(@NonNull Boolean done) { reloadSession(); }
                    @Override public void onError(@NonNull AppError error) {
                        state.postValue(UiState.error(error));
                    }
                });
    }

    private void reloadSession() {
        AppContainer.getAuthRepository().restoreSession(new ResultCallback<UserSession>() {
            @Override public void onSuccess(@NonNull UserSession session) {
                state.postValue(UiState.success(session));
            }
            @Override public void onError(@NonNull AppError error) { state.postValue(UiState.error(error)); }
        });
    }
}
