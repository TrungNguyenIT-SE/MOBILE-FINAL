package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.BiometricChallenge;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.TransferIntent;
import java.util.List;

public interface TransactionRepository {
    void loadAccounts(ResultCallback<List<BankAccount>> callback);
    void loadBeneficiaries(ResultCallback<List<Beneficiary>> callback);
    void resolve(String kind, String bankCode, String accountNumber, ResultCallback<Beneficiary> callback);
    void prepare(String requestId, String kind, String sourceAccountId, String bankCode,
                 String accountNumber, long amountMinor, String note, boolean save,
                 ResultCallback<TransferIntent> callback);
    void createOtp(String transferId, ResultCallback<OtpChallenge> callback);
    void createSmartOtp(String transferId, String pin, ResultCallback<OtpChallenge> callback);
    void verifyOtp(String transferId, String challengeId, String code,
                   ResultCallback<String> callback);
    void registerBiometricCredential(String keyId, String publicKey,
                                     ResultCallback<Boolean> callback);
    void createBiometricChallenge(String transferId, String otpProofId, float[] faceEmbedding,
                                  ResultCallback<BiometricChallenge> callback);
    void verifyBiometric(String transferId, String challengeId, String keyId,
                         String signature, ResultCallback<String> callback);
    void verifyFaceInApp(String transferId, String challengeId,
                         ResultCallback<String> callback);
    void commit(String transferId, String challengeId, String code, String otpProofId,
                String faceProofId,
                ResultCallback<TransferIntent> callback);
    void get(String transferId, ResultCallback<TransferIntent> callback);
}
