package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.TransferIntent;
import java.util.List;
import java.io.File;

public interface TransactionRepository {
    void loadAccounts(ResultCallback<List<BankAccount>> callback);
    void loadBeneficiaries(ResultCallback<List<Beneficiary>> callback);
    void resolve(String kind, String bankCode, String accountNumber, ResultCallback<Beneficiary> callback);
    void prepare(String requestId, String kind, String sourceAccountId, String bankCode,
                 String accountNumber, long amountMinor, String note, boolean save,
                 ResultCallback<TransferIntent> callback);
    void createOtp(String transferId, ResultCallback<OtpChallenge> callback);
    void createSmartOtp(String transferId, String pin, ResultCallback<OtpChallenge> callback);
    void uploadFace(String transferId, File image, ResultCallback<String> callback);
    void commit(String transferId, String challengeId, String code, String faceProofId,
                ResultCallback<TransferIntent> callback);
    void get(String transferId, ResultCallback<TransferIntent> callback);
}
