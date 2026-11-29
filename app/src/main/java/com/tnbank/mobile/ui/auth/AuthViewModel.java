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
import com.tnbank.mobile.domain.repository.AuthRepository;

public final class AuthViewModel extends ViewModel {
    private final AuthRepository repository = AppContainer.getAuthRepository();
    private final MutableLiveData<UiState<UserSession>> sessionState =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<Boolean>> recoveryState =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<UserSession>> getSessionState() { return sessionState; }
    public LiveData<UiState<Boolean>> getRecoveryState() { return recoveryState; }

    public void signIn(String email, String password) {
        sessionState.setValue(UiState.loading());
        repository.signIn(email, password, sessionCallback());
    }

    public void restoreSession() {
        sessionState.setValue(UiState.loading());
        repository.restoreSession(sessionCallback());
    }

    public void sendPasswordReset(String email) {
        recoveryState.setValue(UiState.loading());
        repository.sendPasswordReset(email, new ResultCallback<Boolean>() {
            @Override public void onSuccess(@NonNull Boolean value) {
                recoveryState.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                recoveryState.postValue(UiState.error(error));
            }
        });
    }

    public void signOut() {
        repository.signOut();
        sessionState.setValue(UiState.success(UserSession.guest()));
    }

    public UserSession currentSession() { return repository.getCachedSession(); }

    private ResultCallback<UserSession> sessionCallback() {
        return new ResultCallback<UserSession>() {
            @Override public void onSuccess(@NonNull UserSession value) {
                sessionState.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                sessionState.postValue(UiState.error(error));
            }
        };
    }
}
