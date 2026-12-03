package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.security.KycImageProcessor;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.AccountTransaction;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.domain.repository.OfficerRepository;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudflareOfficerRepository implements OfficerRepository {
    private static final int TIMEOUT_MILLIS = 15_000;
    private final FirebaseAuth auth;
    private final String baseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CloudflareOfficerRepository(FirebaseAuth auth, String baseUrl) {
        this.auth = auth;
        this.baseUrl = stripTrailingSlash(baseUrl == null ? "" : baseUrl.trim());
    }

    @Override
    public void createCustomer(Map<String, Object> input, File cccdFront, File cccdBack,
                               List<Double> faceEmbedding,
                               ResultCallback<Map<String, Object>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || baseUrl.isEmpty()) {
            deliverError(callback, new AppError("UNAUTHENTICATED",
                    "Vui lòng đăng nhập lại.", "Officer session is unavailable", false));
            return;
        }
        String enrollmentId = String.valueOf(input.get("kycEnrollmentId"));
        user.getIdToken(true).addOnSuccessListener(result -> executor.execute(() -> {
            try {
                uploadImage("/v1/officer/kyc-enrollments/" + encodePath(enrollmentId) +
                        "/documents/front", cccdFront, result.getToken());
                uploadImage("/v1/officer/kyc-enrollments/" + encodePath(enrollmentId) +
                        "/documents/back", cccdBack, result.getToken());
                Map<String, Object> face = new HashMap<>();
                face.put("faceEmbedding", faceEmbedding);
                execute("POST", "/v1/officer/kyc-enrollments/" + encodePath(enrollmentId) +
                        "/face-template", face, result.getToken());
                Object created = execute("POST", "/v1/customers", input, result.getToken());
                deliverSuccess(callback, asMap(created));
            } catch (ApiException error) {
                deliverError(callback, error.toAppError());
            } catch (IOException | JSONException error) {
                deliverError(callback, new AppError("KYC_UPLOAD_FAILED",
                        "Không thể tải hồ sơ eKYC. Vui lòng thử lại.",
                        error.getMessage(), true));
            }
        })).addOnFailureListener(error -> deliverError(callback, new AppError(
                "TOKEN_ERROR", "Không thể làm mới phiên đăng nhập.",
                error.getMessage(), true)));
    }

    private void uploadImage(String path, File image, String token)
            throws IOException, JSONException, ApiException {
        if (image == null || !image.isFile() || image.length() <= 0) {
            throw new IOException("Identity document image is missing");
        }
        byte[] jpeg = KycImageProcessor.prepareJpeg(image);
        HttpURLConnection connection = (HttpURLConnection) URI.create(baseUrl + path)
                .toURL().openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", "image/jpeg");
        connection.setDoOutput(true);
        connection.setFixedLengthStreamingMode(jpeg.length);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(jpeg);
        }
        int status = connection.getResponseCode();
        String responseBody = readAll(status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream());
        connection.disconnect();
        if (status < 200 || status >= 300) {
            JSONObject envelope = responseBody.isEmpty() ? new JSONObject() : new JSONObject(responseBody);
            JSONObject error = envelope.optJSONObject("error");
            throw new ApiException(status,
                    error == null ? "HTTP_" + status : error.optString("code", "HTTP_" + status),
                    error == null ? "Không thể tải ảnh CCCD." :
                            error.optString("message", "Không thể tải ảnh CCCD."));
        }
    }

    @Override
    public void searchCustomer(String query, ResultCallback<CustomerOverview> callback) {
        String encoded = urlEncode(query.trim());
        request("GET", "/v1/customers/search?q=" + encoded, null, callback,
                value -> toOverview(asMap(value)));
    }

    @Override
    public void openAdditionalAccounts(String uid, List<String> accountTypes,
                                       ResultCallback<Boolean> callback) {
        Map<String, Object> input = new HashMap<>();
        input.put("accountTypes", accountTypes);
        request("POST", "/v1/customers/" + encodePath(uid) + "/accounts", input, callback,
                ignored -> Boolean.TRUE);
    }

    @Override
    public void updateCustomer(String uid, Map<String, Object> patch, ResultCallback<Boolean> callback) {
        Map<String, Object> input = new HashMap<>();
        input.put("patch", patch);
        request("PATCH", "/v1/customers/" + encodePath(uid) + "/profile", input, callback,
                ignored -> Boolean.TRUE);
    }

    @Override
    public void setCustomerStatus(String uid, UserStatus status, ResultCallback<Boolean> callback) {
        Map<String, Object> input = new HashMap<>();
        input.put("status", status.name());
        request("PATCH", "/v1/customers/" + encodePath(uid) + "/status", input, callback,
                ignored -> Boolean.TRUE);
    }

    @Override
    public void deleteCustomer(String uid, ResultCallback<Boolean> callback) {
        request("DELETE", "/v1/customers/" + encodePath(uid) + "/delete", null, callback,
                ignored -> Boolean.TRUE);
    }

    private <T> void request(
            String method,
            String path,
            Map<String, Object> body,
            ResultCallback<T> callback,
            ValueMapper<T> mapper
    ) {
        if (baseUrl.isEmpty()) {
            deliverError(callback, new AppError(
                    "API_NOT_CONFIGURED",
                    "API Cloudflare chưa được cấu hình cho môi trường này.",
                    "BuildConfig.API_BASE_URL is empty",
                    false
            ));
            return;
        }
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            deliverError(callback, new AppError(
                    "UNAUTHENTICATED", "Vui lòng đăng nhập lại.", "FirebaseUser is null", false
            ));
            return;
        }
        user.getIdToken(true)
                .addOnSuccessListener(result -> executor.execute(() -> {
                    try {
                        Object data = execute(method, path, body, result.getToken());
                        deliverSuccess(callback, mapper.map(data));
                    } catch (ApiException error) {
                        deliverError(callback, error.toAppError());
                    } catch (IOException | JSONException error) {
                        deliverError(callback, new AppError(
                                "NETWORK_ERROR",
                                "Không thể kết nối API TNBANK. Vui lòng thử lại.",
                                error.getMessage(),
                                true
                        ));
                    } catch (RuntimeException error) {
                        deliverError(callback, new AppError(
                                "RESPONSE_ERROR",
                                "Phản hồi từ máy chủ không hợp lệ.",
                                error.getMessage(),
                                false
                        ));
                    }
                }))
                .addOnFailureListener(error -> deliverError(callback, new AppError(
                        "TOKEN_ERROR", "Không thể làm mới phiên đăng nhập.", error.getMessage(), true
                )));
    }

    private Object execute(String method, String path, Map<String, Object> body, String token)
            throws IOException, JSONException, ApiException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(baseUrl + path).toURL().openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Accept", "application/json");
        connection.setUseCaches(false);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] payload = new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
        String responseBody = readAll(stream);
        connection.disconnect();
        JSONObject envelope = responseBody.isEmpty() ? new JSONObject() : new JSONObject(responseBody);
        if (status < 200 || status >= 300) {
            JSONObject error = envelope.optJSONObject("error");
            throw new ApiException(
                    status,
                    error == null ? "HTTP_" + status : error.optString("code", "HTTP_" + status),
                    error == null ? "Dịch vụ đang bận. Vui lòng thử lại." :
                            error.optString("message", "Dịch vụ đang bận. Vui lòng thử lại.")
            );
        }
        return jsonToValue(envelope.opt("data"));
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) output.append(line);
            return output.toString();
        }
    }

    private <T> void deliverSuccess(ResultCallback<T> callback, T value) {
        mainHandler.post(() -> callback.onSuccess(value));
    }

    private <T> void deliverError(ResultCallback<T> callback, AppError error) {
        mainHandler.post(() -> callback.onError(error));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static CustomerOverview toOverview(Map<String, Object> response) {
        String uid = stringValue(response.get("uid"));
        Map<String, Object> user = asMap(response.get("user"));
        Map<String, Object> profile = asMap(response.get("profile"));
        CustomerProfile customerProfile = new CustomerProfile(
                uid, stringValue(profile.get("customerId")), stringValue(profile.get("fullName")),
                stringValue(profile.get("dateOfBirth")), stringValue(profile.get("phone")),
                stringValue(profile.get("address")), stringValue(profile.get("kycStatus"))
        );
        List<BankAccount> accounts = new ArrayList<>();
        Object rawAccounts = response.get("accounts");
        if (rawAccounts instanceof List) {
            for (Object raw : (List<Object>) rawAccounts) {
                Map<String, Object> account = asMap(raw);
                Object balanceValue = account.get("balanceMinor");
                long balance = balanceValue instanceof Number ? ((Number) balanceValue).longValue() : 0L;
                accounts.add(new BankAccount(
                        stringValue(account.get("id")), stringValue(account.get("accountNumber")),
                        stringValue(account.get("type")), stringValue(account.get("currency")),
                        stringValue(account.get("status")), balance
                ));
            }
        }
        List<AccountTransaction> transactions = new ArrayList<>();
        Object rawTransactions = response.get("transactions");
        if (rawTransactions instanceof List) {
            for (Object raw : (List<Object>) rawTransactions) {
                Map<String, Object> transaction = asMap(raw);
                transactions.add(new AccountTransaction(
                        stringValue(transaction.get("id")), stringValue(transaction.get("type")),
                        longValue(transaction.get("amountMinor")),
                        stringValue(transaction.get("currency")), stringValue(transaction.get("status")),
                        stringValue(transaction.get("createdAt")),
                        longValue(transaction.get("balanceAfterMinor")),
                        stringValue(transaction.get("direction")),
                        stringValue(transaction.get("counterpartyName")),
                        stringValue(transaction.get("counterpartyAccountMasked")),
                        stringValue(transaction.get("note"))
                ));
            }
        }
        return new CustomerOverview(
                customerProfile, accounts, transactions, stringValue(user.get("email")),
                UserStatus.fromServer(stringValue(user.get("status")))
        );
    }

    private static long longValue(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static Object jsonToValue(Object value) throws JSONException {
        if (value == null || value == JSONObject.NULL) return null;
        if (value instanceof JSONObject) {
            Map<String, Object> map = new HashMap<>();
            JSONObject object = (JSONObject) value;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                map.put(key, jsonToValue(object.get(key)));
            }
            return map;
        }
        if (value instanceof JSONArray) {
            List<Object> list = new ArrayList<>();
            JSONArray array = (JSONArray) value;
            for (int index = 0; index < array.length(); index++) {
                list.add(jsonToValue(array.get(index)));
            }
            return list;
        }
        return value;
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static String encodePath(String value) {
        return urlEncode(value).replace("+", "%20");
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is unavailable", impossible);
        }
    }

    private interface ValueMapper<T> {
        T map(Object value);
    }

    private static final class ApiException extends Exception {
        private final int status;
        private final String code;

        private ApiException(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }

        private AppError toAppError() {
            return new AppError(code, getMessage(), "HTTP " + status, status >= 500 || status == 429);
        }
    }
}
