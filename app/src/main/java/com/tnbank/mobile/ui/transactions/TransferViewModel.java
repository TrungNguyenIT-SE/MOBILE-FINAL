package com.tnbank.mobile.ui.transactions;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.TransferIntent;
import com.tnbank.mobile.domain.repository.TransactionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.io.File;

public final class TransferViewModel extends ViewModel {
    public static final class State {
        public final List<BankAccount> accounts; public final List<Beneficiary> beneficiaries;
        public final Beneficiary resolved; public final TransferIntent transfer; public final OtpChallenge otp;
        public final String faceProofId; public final boolean loading; public final String error;
        State(List<BankAccount> a, List<Beneficiary> b, Beneficiary r, TransferIntent t, OtpChallenge o, String f, boolean l, String e) {
            accounts=a; beneficiaries=b; resolved=r; transfer=t; otp=o; faceProofId=f; loading=l; error=e; }
    }
    private final TransactionRepository repository = AppContainer.getTransactionRepository();
    private final MutableLiveData<State> state = new MutableLiveData<>(new State(new ArrayList<>(), new ArrayList<>(), null, null, null, "", false, ""));
    public LiveData<State> getState() { return state; }

    public void load() {
        setLoading();
        repository.loadAccounts(new ResultCallback<List<BankAccount>>() {
            @Override public void onSuccess(List<BankAccount> accounts) {
                repository.loadBeneficiaries(new ResultCallback<List<Beneficiary>>() {
                    @Override public void onSuccess(List<Beneficiary> beneficiaries) { state.setValue(new State(accounts, beneficiaries, null, null, null, "", false, "")); }
                    @Override public void onError(AppError error) { state.setValue(new State(accounts, new ArrayList<>(), null, null, null, "", false, error.getUserMessage())); }
                });
            }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void resolve(String kind, String bank, String number) {
        setLoading(); repository.resolve(kind, bank, number, new ResultCallback<Beneficiary>() {
            @Override public void onSuccess(Beneficiary value) { State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,value,null,null,"",false,"")); }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void clearResolution() {
        State s = current();
        if (s.resolved == null && s.transfer == null && s.otp == null) return;
        state.setValue(new State(s.accounts, s.beneficiaries, null, null, null, "", false, ""));
    }

    public void prepare(String kind, String source, String bank, String number, long amount, String note, boolean save) {
        State before = current();
        if (before.resolved == null || !kind.equals(before.resolved.getKind())
                || !bank.equals(before.resolved.getBankCode())
                || !number.equals(before.resolved.getAccountNumber())) {
            state.setValue(new State(before.accounts, before.beneficiaries, null, null, null,
                    "", false, "Hãy kiểm tra và xác nhận tài khoản người nhận trước khi nhập số tiền."));
            return;
        }
        setLoading(); repository.prepare("mobile-" + UUID.randomUUID(), kind, source, bank, number, amount, note, save,
                new ResultCallback<TransferIntent>() {
                    @Override public void onSuccess(TransferIntent value) {
                        if ("SMART_OTP".equals(value.getVerificationMode())) {
                            State s=current();
                            state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,
                                    value,null,"",false,""));
                        } else {
                            repository.createOtp(value.getId(), new ResultCallback<OtpChallenge>() {
                                @Override public void onSuccess(OtpChallenge otp) {
                                    State s=current(); state.setValue(new State(s.accounts,
                                            s.beneficiaries,s.resolved,value,otp,"",false,""));
                                }
                                @Override public void onError(AppError error) { fail(error); }
                            });
                        }
                    }
                    @Override public void onError(AppError error) { fail(error); }
                });
    }

    public void uploadFace(File image) {
        State before=current(); if (before.transfer==null) return; setLoading();
        repository.uploadFace(before.transfer.getId(), image, new ResultCallback<String>() {
            @Override public void onSuccess(String proof) { State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,s.transfer,s.otp,proof,false,"")); }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void createSmartOtp(String pin) {
        State before=current();
        if (before.transfer==null || before.otp!=null ||
                !"SMART_OTP".equals(before.transfer.getVerificationMode())) return;
        setLoading();
        repository.createSmartOtp(before.transfer.getId(), pin, new ResultCallback<OtpChallenge>() {
            @Override public void onSuccess(OtpChallenge otp) {
                State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,
                        s.transfer,otp,s.faceProofId,false,""));
            }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    public void commit(String code) {
        State before=current(); if (before.transfer==null || before.otp==null) return; setLoading();
        repository.commit(before.transfer.getId(), before.otp.getChallengeId(), code,
                before.faceProofId, new ResultCallback<TransferIntent>() {
            @Override public void onSuccess(TransferIntent value) { refreshAccountsAfterCommit(value); }
            @Override public void onError(AppError error) {
                if (error.isRetryable()) repository.get(before.transfer.getId(), new ResultCallback<TransferIntent>() {
                    @Override public void onSuccess(TransferIntent value) { State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,value,s.otp,s.faceProofId,false,"")); }
                    @Override public void onError(AppError ignored) { fail(error); }
                }); else fail(error);
            }
        });
    }
    private void refreshAccountsAfterCommit(TransferIntent value) {
        State before = current();
        repository.loadAccounts(new ResultCallback<List<BankAccount>>() {
            @Override public void onSuccess(List<BankAccount> accounts) {
                State s = current();
                state.setValue(new State(accounts, s.beneficiaries, s.resolved, value,
                        s.otp, s.faceProofId, false, ""));
            }
            @Override public void onError(AppError ignored) {
                State s = current();
                state.setValue(new State(before.accounts, s.beneficiaries, s.resolved, value,
                        s.otp, s.faceProofId, false, ""));
            }
        });
    }
    private State current() { return state.getValue(); }
    private void setLoading() { State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,s.transfer,s.otp,s.faceProofId,true,"")); }
    private void fail(AppError e) { State s=current(); state.setValue(new State(s.accounts,s.beneficiaries,s.resolved,s.transfer,s.otp,s.faceProofId,false,e.getUserMessage())); }
}
