package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.SmartOtpStatus;

import java.io.File;
import java.util.List;

public interface SecurityRepository {
    void getMyKyc(ResultCallback<KycSubmission> callback);
    void submitKyc(File image, ResultCallback<KycSubmission> callback);
    void createOtp(String purpose, ResultCallback<OtpChallenge> callback);
    void verifyOtp(String challengeId, String code, ResultCallback<Boolean> callback);
    void getSmartOtpStatus(ResultCallback<SmartOtpStatus> callback);
    void configureSmartOtp(String pin, ResultCallback<SmartOtpStatus> callback);
    void setSmartOtpEnabled(boolean enabled, ResultCallback<SmartOtpStatus> callback);
    void completeInitialPasswordChange(String newPassword, ResultCallback<Boolean> callback);
    void listPendingKyc(ResultCallback<List<KycSubmission>> callback);
    void downloadKycImage(String submissionId, ResultCallback<byte[]> callback);
    void reviewKyc(String submissionId, String decision, String reason,
                   ResultCallback<Boolean> callback);
}
