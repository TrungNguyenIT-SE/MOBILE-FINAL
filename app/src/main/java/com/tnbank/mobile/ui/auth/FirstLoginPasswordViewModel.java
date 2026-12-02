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
import com.tnbank.mobile.domain.repository.SecurityRepository;

public final class FirstLoginPasswordViewModel extends ViewModel {
    private final MutableLiveData<UiState<UserSession>> state = new MutableLiveData<>(UiState.idle());
    private final AuthRepository authRepository = AppContainer.getAuthRepository();
    private final SecurityRepository securityRepository = AppContainer.getSecurityRepository();
    public LiveData<UiState<UserSession>> getState() { return state; }

    public void changePassword(String password) {
        state.setValue(UiState.loading());
        String email = authRepository.getCachedSession().getEmail();
        securityRepository.completeInitialPasswordChange(password,
                new ResultCallback<Boolean>() {
                    @Override public void onSuccess(@NonNull Boolean done) {
                        reauthenticate(email, password);
                    }
                    @Override public void onError(@NonNull AppError error) {
                        state.postValue(UiState.error(error));
                    }
                });
    }

    private void reauthenticate(String email, String newPassword) {
        if (email == null || email.trim().isEmpty()) {
            authRepository.signOut();
            state.postValue(UiState.error(reauthenticationRequired("Cached email is empty")));
            return;
        }
        // Updating a Firebase password through the trusted backend revokes the old
        // refresh token. Sign in again instead of trying to restore that stale session.
        authRepository.signIn(email, newPassword, new ResultCallback<UserSession>() {
            @Override public void onSuccess(@NonNull UserSession session) {
                state.postValue(UiState.success(session));
            }
            @Override public void onError(@NonNull AppError error) {
                authRepository.signOut();
                state.postValue(UiState.error(reauthenticationRequired(error.getTechnicalMessage())));
            }
        });
    }

    private static AppError reauthenticationRequired(String technicalMessage) {
        return new AppError("REAUTHENTICATION_REQUIRED",
                "Mật khẩu đã được đổi thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.",
                technicalMessage, false);
    }
}
