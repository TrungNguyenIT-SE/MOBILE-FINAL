package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.BiometricChallenge;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.TransferIntent;
import com.tnbank.mobile.domain.repository.TransactionRepository;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudflareTransactionRepository implements TransactionRepository {
    private final FirebaseAuth auth;
    private final String baseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    public CloudflareTransactionRepository(FirebaseAuth auth, String baseUrl) {
        this.auth = auth;
        String value = baseUrl == null ? "" : baseUrl.trim();
        this.baseUrl = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    @Override public void loadAccounts(ResultCallback<List<BankAccount>> callback) {
        request("GET", "/v1/accounts", null, callback, value -> {
            List<BankAccount> result = new ArrayList<>();
            JSONArray items = (JSONArray) value;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                if ("CHECKING".equals(item.optString("type")) && "ACTIVE".equals(item.optString("status")))
                    result.add(account(item));
            }
            return result;
        });
    }

    @Override public void loadBeneficiaries(ResultCallback<List<Beneficiary>> callback) {
        request("GET", "/v1/beneficiaries", null, callback, value -> {
            List<Beneficiary> result = new ArrayList<>();
            JSONArray items = (JSONArray) value;
            for (int i = 0; i < items.length(); i++) result.add(beneficiary(items.getJSONObject(i)));
            return result;
        });
    }

    @Override public void resolve(String kind, String bankCode, String number, ResultCallback<Beneficiary> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("kind", kind); body.put("bankCode", bankCode);
        body.put("destinationAccountNumber", number);
        request("POST", "/v1/transfers/resolve", body, callback,
                value -> beneficiary((JSONObject) value));
    }

    @Override public void prepare(String requestId, String kind, String source, String bank, String number,
                                  long amount, String note, boolean save, ResultCallback<TransferIntent> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("requestId", requestId); body.put("kind", kind); body.put("sourceAccountId", source);
        body.put("bankCode", bank); body.put("destinationAccountNumber", number);
        body.put("amountMinor", amount); body.put("currency", "VND"); body.put("note", note);
        body.put("saveBeneficiary", save);
        request("POST", "/v1/transfers", body, callback, value -> transfer((JSONObject) value));
    }

    @Override public void createOtp(String transferId, ResultCallback<OtpChallenge> callback) {
        Map<String, Object> body = new HashMap<>(); body.put("purpose", "TRANSFER"); body.put("targetId", transferId);
        request("POST", "/v1/2fa/challenges", body, callback, value -> otp((JSONObject) value));
    }

    @Override public void createSmartOtp(String transferId, String pin,
                                         ResultCallback<OtpChallenge> callback) {
        Map<String, Object> body = new HashMap<>(); body.put("pin", pin);
        request("POST", "/v1/transfers/" + encode(transferId) + "/smart-otp", body, callback,
                value -> otp((JSONObject) value));
    }

    @Override public void verifyOtp(String transferId, String challengeId, String code,
                                    ResultCallback<String> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("challengeId", challengeId); body.put("code", code);
        request("POST", "/v1/transfers/" + encode(transferId) + "/verify-otp", body,
                callback, value -> ((JSONObject) value).optString("otpProofId"));
    }

    @Override public void registerBiometricCredential(String keyId, String publicKey,
                                                       ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("keyId", keyId); body.put("publicKey", publicKey);
        request("POST", "/v1/security/biometric-credentials", body, callback, value -> true);
    }

    @Override public void createBiometricChallenge(String transferId, String otpProofId,
                                                    float[] faceEmbedding,
                                                    ResultCallback<BiometricChallenge> callback) {
        List<Double> embedding = new ArrayList<>(faceEmbedding.length);
        for (float value : faceEmbedding) embedding.add((double) value);
        Map<String, Object> body = new HashMap<>();
        body.put("otpProofId", otpProofId);
        body.put("faceEmbedding", embedding);
        request("POST", "/v1/transfers/" + encode(transferId) + "/biometric-challenges",
                body, callback, value -> {
                    JSONObject item = (JSONObject) value;
                    return new BiometricChallenge(item.optString("challengeId"),
                            item.optString("message"), item.optString("expiresAt"));
                });
    }

    @Override public void verifyBiometric(String transferId, String challengeId, String keyId,
                                          String signature, ResultCallback<String> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("challengeId", challengeId); body.put("keyId", keyId);
        body.put("signature", signature);
        request("POST", "/v1/transfers/" + encode(transferId) + "/biometric-verifications",
                body, callback, value -> ((JSONObject) value).optString("faceProofId"));
    }

    @Override public void verifyFaceInApp(String transferId, String challengeId,
                                          ResultCallback<String> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("challengeId", challengeId);
        body.put("mode", "APP_FACE");
        request("POST", "/v1/transfers/" + encode(transferId) + "/biometric-verifications",
                body, callback, value -> ((JSONObject) value).optString("faceProofId"));
    }

    @Override public void commit(String transferId, String challengeId, String code,
                                 String otpProofId, String faceProofId,
                                 ResultCallback<TransferIntent> callback) {
        Map<String, Object> body = new HashMap<>();
        if (challengeId != null && !challengeId.isEmpty()) body.put("challengeId", challengeId);
        if (code != null && !code.isEmpty()) body.put("code", code);
        if (otpProofId != null && !otpProofId.isEmpty()) body.put("otpProofId", otpProofId);
        if (faceProofId != null && !faceProofId.isEmpty()) body.put("faceProofId", faceProofId);
        request("POST", "/v1/transfers/" + encode(transferId) + "/commit", body, callback,
                value -> transfer((JSONObject) value));
    }

    @Override public void get(String transferId, ResultCallback<TransferIntent> callback) {
        request("GET", "/v1/transfers/" + encode(transferId), null, callback,
                value -> transfer((JSONObject) value));
    }

    private <T> void request(String method, String path, Map<String, Object> body,
                             ResultCallback<T> callback, Mapper<T> mapper) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || baseUrl.isEmpty()) { error(callback, "UNAUTHENTICATED", "Vui lòng đăng nhập lại.", false); return; }
        user.getIdToken(true).addOnSuccessListener(token -> executor.execute(() -> {
            try {
                T mapped = mapper.map(execute(method, path, body, token.getToken()));
                main.post(() -> callback.onSuccess(mapped));
            }
            catch (ApiFailure failure) { error(callback, failure.code, failure.getMessage(), failure.retryable); }
            catch (Exception failure) { error(callback, "NETWORK_ERROR", "Không thể kết nối dịch vụ giao dịch.", true); }
        })).addOnFailureListener(failure -> error(callback, "TOKEN_ERROR", "Phiên đăng nhập đã hết hạn.", true));
    }

    private Object execute(String method, String path, Map<String, Object> body, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) URI.create(baseUrl + path).toURL().openConnection();
        connection.setRequestMethod(method); connection.setConnectTimeout(20_000); connection.setReadTimeout(20_000);
        connection.setRequestProperty("Authorization", "Bearer " + token); connection.setRequestProperty("Accept", "application/json");
        if (body != null) { connection.setDoOutput(true); connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream output = connection.getOutputStream()) { output.write(new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8)); }}
        return response(connection);
    }

    private Object response(HttpURLConnection connection) throws Exception {
        int status = connection.getResponseCode(); InputStream stream = status < 300 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder text = new StringBuilder(); if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line; while ((line = reader.readLine()) != null) text.append(line); }
        JSONObject envelope = new JSONObject(text.toString());
        if (status < 200 || status >= 300) { JSONObject e = envelope.optJSONObject("error");
            throw new ApiFailure(e == null ? "HTTP_" + status : e.optString("code"),
                    e == null ? "Dịch vụ tạm thời bận." : e.optString("message"), status >= 500 || status == 429); }
        return envelope.opt("data");
    }

    private void error(ResultCallback<?> callback, String code, String message, boolean retryable) {
        main.post(() -> callback.onError(new AppError(code, message, code, retryable)));
    }
    private static BankAccount account(JSONObject v) { return new BankAccount(v.optString("id"), v.optString("accountNumber"),
            v.optString("type"), v.optString("currency", "VND"), v.optString("status"), v.optLong("balanceMinor")); }
    private static Beneficiary beneficiary(JSONObject v) { return new Beneficiary(v.optString("id"), v.optString("kind"),
            v.optString("bankCode"), v.optString("accountNumber"), v.optString("displayName", v.optString("accountName"))); }
    private static TransferIntent transfer(JSONObject v) { return new TransferIntent(v.optString("transferId", v.optString("id")),
            v.optString("transactionId"), v.optString("status"), v.optString("destinationAccountName"),
            v.optString("destinationMasked"), v.optLong("amountMinor"), v.optBoolean("faceRequired"),
            v.optString("verificationMode", "OTP"), v.optString("completedAt"),
            v.optString("destinationBankCode"), v.optString("note")); }
    private static OtpChallenge otp(JSONObject v) { return new OtpChallenge(v.optString("challengeId"), v.optString("purpose"),
            v.optString("expiresAt"), v.optString("resendAt"), v.optString("demoCode"), v.optInt("attemptsRemaining")); }
    private static String encode(String value) {
        try { return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new IllegalStateException(impossible); }
    }
    private interface Mapper<T> { T map(Object value) throws Exception; }
    private static final class ApiFailure extends Exception { final String code; final boolean retryable;
        ApiFailure(String code, String message, boolean retryable) { super(message); this.code = code; this.retryable = retryable; }}
}
