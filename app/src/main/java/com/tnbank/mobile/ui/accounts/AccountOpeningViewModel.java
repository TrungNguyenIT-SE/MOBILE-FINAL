package com.tnbank.mobile.ui.accounts;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.repository.AccountRepository;
import com.tnbank.mobile.domain.repository.SecurityRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AccountOpeningViewModel extends ViewModel {
    public enum Stage { IDLE, SENDING_OTP, OTP_READY, VERIFYING, SUCCESS, ERROR }

    public static final class State {
        private final Stage stage;
        private final OtpChallenge challenge;
        private final AppError error;

        private State(Stage stage, OtpChallenge challenge, AppError error) {
            this.stage = stage;
            this.challenge = challenge;
            this.error = error;
        }

        public Stage getStage() { return stage; }
        public OtpChallenge getChallenge() { return challenge; }
        public AppError getError() { return error; }
    }

    private final SecurityRepository securityRepository = AppContainer.getSecurityRepository();
    private final AccountRepository accountRepository = AppContainer.getAccountRepository();
    private final MutableLiveData<State> state = new MutableLiveData<>(
            new State(Stage.IDLE, null, null));
    private List<String> pendingTypes = Collections.emptyList();

    public LiveData<State> getState() { return state; }

    public void requestOtp(List<String> accountTypes) {
        pendingTypes = Collections.unmodifiableList(new ArrayList<>(accountTypes));
        state.setValue(new State(Stage.SENDING_OTP, null, null));
        securityRepository.createOtp("OPEN_ACCOUNT", new ResultCallback<OtpChallenge>() {
            @Override public void onSuccess(@NonNull OtpChallenge value) {
                state.setValue(new State(Stage.OTP_READY, value, null));
            }

            @Override public void onError(@NonNull AppError error) {
                state.setValue(new State(Stage.ERROR, null, error));
            }
        });
    }

    public void confirm(String code) {
        State current = state.getValue();
        if (current == null || current.challenge == null || current.stage != Stage.OTP_READY) return;
        OtpChallenge challenge = current.challenge;
        state.setValue(new State(Stage.VERIFYING, challenge, null));
        securityRepository.verifyOtp(challenge.getChallengeId(), code, new ResultCallback<Boolean>() {
            @Override public void onSuccess(@NonNull Boolean ignored) {
                accountRepository.openAdditionalAccounts(pendingTypes, challenge.getChallengeId(),
                        new ResultCallback<Boolean>() {
                            @Override public void onSuccess(@NonNull Boolean value) {
                                state.setValue(new State(Stage.SUCCESS, challenge, null));
                            }

                            @Override public void onError(@NonNull AppError error) {
                                state.setValue(new State(Stage.ERROR, challenge, error));
                            }
                        });
            }

            @Override public void onError(@NonNull AppError error) {
                state.setValue(new State(Stage.ERROR, challenge, error));
            }
        });
    }

    public void reset() {
        pendingTypes = Collections.emptyList();
        state.setValue(new State(Stage.IDLE, null, null));
    }
}
