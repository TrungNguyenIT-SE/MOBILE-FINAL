package com.tnbank.mobile.ui.transactions;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.BiometricChallenge;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.TransferIntent;
import com.tnbank.mobile.domain.repository.TransactionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TransferViewModel extends ViewModel {
    public static final class State {
        public final List<BankAccount> accounts;
        public final List<Beneficiary> beneficiaries;
        public final Beneficiary resolved;
        public final TransferIntent transfer;
        public final OtpChallenge otp;
        public final String otpProofId;
        public final String faceProofId;
        public final boolean loading;
        public final String error;

        State(List<BankAccount> accounts, List<Beneficiary> beneficiaries,
              Beneficiary resolved, TransferIntent transfer, OtpChallenge otp,
              String otpProofId, String faceProofId, boolean loading, String error) {
            this.accounts = accounts;
            this.beneficiaries = beneficiaries;
            this.resolved = resolved;
            this.transfer = transfer;
            this.otp = otp;
            this.otpProofId = otpProofId;
            this.faceProofId = faceProofId;
            this.loading = loading;
            this.error = error;
        }
    }

    private final TransactionRepository repository = AppContainer.getTransactionRepository();
    private final MutableLiveData<State> state = new MutableLiveData<>(emptyState());

    public LiveData<State> getState() { return state; }

    public void load() {
        setLoading();
        repository.loadAccounts(new ResultCallback<List<BankAccount>>() {
            @Override public void onSuccess(List<BankAccount> accounts) {
                repository.loadBeneficiaries(new ResultCallback<List<Beneficiary>>() {
                    @Override public void onSuccess(List<Beneficiary> beneficiaries) {
                        state.setValue(new State(accounts, beneficiaries, null, null, null,
                                "", "", false, ""));
                    }

                    @Override public void onError(AppError error) {
                        state.setValue(new State(accounts, new ArrayList<>(), null, null, null,
                                "", "", false, error.getUserMessage()));
                    }
                });
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void resolve(String kind, String bank, String number) {
        setLoading();
        repository.resolve(kind, bank, number, new ResultCallback<Beneficiary>() {
            @Override public void onSuccess(Beneficiary value) {
                State current = current();
                state.setValue(new State(current.accounts, current.beneficiaries, value,
                        null, null, "", "", false, ""));
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void clearResolution() {
        State current = current();
        if (current.resolved == null && current.transfer == null && current.otp == null) return;
        state.setValue(new State(current.accounts, current.beneficiaries, null, null, null,
                "", "", false, ""));
    }

    public void prepare(String kind, String source, String bank, String number, long amount,
                        String note, boolean save) {
        State before = current();
        if (before.resolved == null || !kind.equals(before.resolved.getKind())
                || !bank.equals(before.resolved.getBankCode())
                || !number.equals(before.resolved.getAccountNumber())) {
            state.setValue(new State(before.accounts, before.beneficiaries, null, null, null,
                    "", "", false,
                    "Hãy kiểm tra và xác nhận tài khoản người nhận trước khi nhập số tiền."));
            return;
        }
        setLoading();
        repository.prepare("mobile-" + UUID.randomUUID(), kind, source, bank, number, amount,
                note, save, new ResultCallback<TransferIntent>() {
            @Override public void onSuccess(TransferIntent value) {
                if (save) refreshBeneficiaries();
                if ("SMART_OTP".equals(value.getVerificationMode())) {
                    State current = current();
                    state.setValue(new State(current.accounts, current.beneficiaries,
                            current.resolved, value, null, "", "", false, ""));
                } else {
                    repository.createOtp(value.getId(), new ResultCallback<OtpChallenge>() {
                        @Override public void onSuccess(OtpChallenge otp) {
                            State current = current();
                            state.setValue(new State(current.accounts, current.beneficiaries,
                                    current.resolved, value, otp, "", "", false, ""));
                        }

                        @Override public void onError(AppError error) { fail(error); }
                    });
                }
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    private void refreshBeneficiaries() {
        repository.loadBeneficiaries(new ResultCallback<List<Beneficiary>>() {
            @Override public void onSuccess(List<Beneficiary> beneficiaries) {
                State current = current();
                state.setValue(copy(current, current.accounts, beneficiaries, current.transfer,
                        current.otp, current.otpProofId, current.faceProofId,
                        current.loading, current.error));
            }

            @Override public void onError(AppError ignored) { }
        });
    }

    public void createSmartOtp(String pin) {
        State before = current();
        if (before.transfer == null || before.otp != null
                || !"SMART_OTP".equals(before.transfer.getVerificationMode())) return;
        setLoading();
        repository.createSmartOtp(before.transfer.getId(), pin, new ResultCallback<OtpChallenge>() {
            @Override public void onSuccess(OtpChallenge otp) {
                State current = current();
                state.setValue(copy(current, current.accounts, current.beneficiaries,
                        current.transfer, otp, "", current.faceProofId, false, ""));
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void verifyOtpForFace(String code) {
        State before = current();
        if (before.transfer == null || before.otp == null || !before.transfer.isFaceRequired()) return;
        setLoading();
        repository.verifyOtp(before.transfer.getId(), before.otp.getChallengeId(), code,
                new ResultCallback<String>() {
            @Override public void onSuccess(String proofId) {
                State current = current();
                state.setValue(copy(current, current.accounts, current.beneficiaries,
                        current.transfer, current.otp, proofId, "", false, ""));
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void beginBiometric(String keyId, String publicKey, float[] faceEmbedding,
                               ResultCallback<BiometricChallenge> callback) {
        State before = current();
        if (before.transfer == null || !before.transfer.isFaceRequired()
                || before.otpProofId.isEmpty()) return;
        setLoading();
        repository.registerBiometricCredential(keyId, publicKey, new ResultCallback<Boolean>() {
            @Override public void onSuccess(Boolean ignored) {
                repository.createBiometricChallenge(before.transfer.getId(), before.otpProofId,
                        faceEmbedding, new ResultCallback<BiometricChallenge>() {
                    @Override public void onSuccess(BiometricChallenge challenge) {
                        State current = current();
                        state.setValue(copy(current, current.accounts, current.beneficiaries,
                                current.transfer, current.otp, current.otpProofId,
                                current.faceProofId, false, ""));
                        callback.onSuccess(challenge);
                    }

                    @Override public void onError(AppError error) {
                        fail(error);
                        callback.onError(error);
                    }
                });
            }

            @Override public void onError(AppError error) {
                fail(error);
                callback.onError(error);
            }
        });
    }

    public void verifyBiometric(String challengeId, String keyId, String signature) {
        State before = current();
        if (before.transfer == null || before.otpProofId.isEmpty()) return;
        setLoading();
        repository.verifyBiometric(before.transfer.getId(), challengeId, keyId, signature,
                new ResultCallback<String>() {
            @Override public void onSuccess(String faceProofId) {
                State current = current();
                state.setValue(copy(current, current.accounts, current.beneficiaries,
                        current.transfer, current.otp, current.otpProofId, faceProofId,
                        true, ""));
                commitHighValue(current.otpProofId, faceProofId);
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void verifyFaceInApp(float[] faceEmbedding) {
        State before = current();
        if (before.transfer == null || !before.transfer.isFaceRequired()
                || before.otpProofId.isEmpty() || faceEmbedding == null
                || faceEmbedding.length != 128) return;
        setLoading();
        repository.createBiometricChallenge(before.transfer.getId(), before.otpProofId,
                faceEmbedding, new ResultCallback<BiometricChallenge>() {
            @Override public void onSuccess(BiometricChallenge challenge) {
                repository.verifyFaceInApp(before.transfer.getId(), challenge.getChallengeId(),
                        new ResultCallback<String>() {
                    @Override public void onSuccess(String faceProofId) {
                        State current = current();
                        state.setValue(copy(current, current.accounts, current.beneficiaries,
                                current.transfer, current.otp, current.otpProofId, faceProofId,
                                true, ""));
                        commitHighValue(current.otpProofId, faceProofId);
                    }

                    @Override public void onError(AppError error) { fail(error); }
                });
            }

            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void commit(String code) {
        State before = current();
        if (before.transfer == null || before.otp == null || before.transfer.isFaceRequired()) return;
        setLoading();
        repository.commit(before.transfer.getId(), before.otp.getChallengeId(), code,
                "", "", commitCallback(before));
    }

    private void commitHighValue(String otpProofId, String faceProofId) {
        State before = current();
        if (before.transfer == null) return;
        repository.commit(before.transfer.getId(), "", "", otpProofId, faceProofId,
                commitCallback(before));
    }

    private ResultCallback<TransferIntent> commitCallback(State before) {
        return new ResultCallback<TransferIntent>() {
            @Override public void onSuccess(TransferIntent value) { refreshAccountsAfterCommit(value); }

            @Override public void onError(AppError error) {
                if (error.isRetryable()) {
                    repository.get(before.transfer.getId(), new ResultCallback<TransferIntent>() {
                        @Override public void onSuccess(TransferIntent value) {
                            State current = current();
                            state.setValue(copy(current, current.accounts, current.beneficiaries,
                                    value, current.otp, current.otpProofId,
                                    current.faceProofId, false, ""));
                        }

                        @Override public void onError(AppError ignored) { fail(error); }
                    });
                } else {
                    fail(error);
                }
            }
        };
    }

    private void refreshAccountsAfterCommit(TransferIntent value) {
        State before = current();
        repository.loadAccounts(new ResultCallback<List<BankAccount>>() {
            @Override public void onSuccess(List<BankAccount> accounts) {
                State current = current();
                state.setValue(copy(current, accounts, current.beneficiaries, value,
                        current.otp, current.otpProofId, current.faceProofId, false, ""));
            }

            @Override public void onError(AppError ignored) {
                State current = current();
                state.setValue(copy(current, before.accounts, current.beneficiaries, value,
                        current.otp, current.otpProofId, current.faceProofId, false, ""));
            }
        });
    }

    private static State emptyState() {
        return new State(new ArrayList<>(), new ArrayList<>(), null, null, null,
                "", "", false, "");
    }

    private State copy(State source, List<BankAccount> accounts,
                       List<Beneficiary> beneficiaries, TransferIntent transfer,
                       OtpChallenge otp, String otpProofId, String faceProofId,
                       boolean loading, String error) {
        return new State(accounts, beneficiaries, source.resolved, transfer, otp,
                otpProofId, faceProofId, loading, error);
    }

    private State current() { return state.getValue(); }

    private void setLoading() {
        State current = current();
        state.setValue(copy(current, current.accounts, current.beneficiaries,
                current.transfer, current.otp, current.otpProofId, current.faceProofId,
                true, ""));
    }

    private void fail(AppError error) {
        State current = current();
        state.setValue(copy(current, current.accounts, current.beneficiaries,
                current.transfer, current.otp, current.otpProofId, current.faceProofId,
                false, error.getUserMessage()));
    }
}
