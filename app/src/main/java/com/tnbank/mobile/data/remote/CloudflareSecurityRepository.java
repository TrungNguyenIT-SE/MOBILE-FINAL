package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.SmartOtpStatus;
import com.tnbank.mobile.domain.repository.SecurityRepository;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudflareSecurityRepository implements SecurityRepository {
    private static final int TIMEOUT_MILLIS = 20_000;
    private final FirebaseAuth auth;
    private final String baseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CloudflareSecurityRepository(FirebaseAuth auth, String baseUrl) {
        this.auth = auth;
        String value = baseUrl == null ? "" : baseUrl.trim();
        this.baseUrl = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    @Override
    public void getMyKyc(ResultCallback<KycSubmission> callback) {
        jsonRequest("GET", "/v1/kyc/me", null, callback,
                value -> toKyc((JSONObject) value));
    }

    @Override
    public void submitKyc(File image, ResultCallback<KycSubmission> callback) {
        withToken(callback, token -> {
            byte[] payload = prepareKycImage(image);
            HttpURLConnection connection = open("POST", "/v1/kyc/submissions", token);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(payload.length);
            connection.setRequestProperty("Content-Type", "image/jpeg");
            connection.setRequestProperty("X-TNBANK-KYC-Consent", "accepted");
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }
            return toKyc((JSONObject) responseData(connection));
        });
    }

    @Override
    public void createOtp(String purpose, ResultCallback<OtpChallenge> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("purpose", purpose);
        jsonRequest("POST", "/v1/2fa/challenges", body, callback,
                value -> toOtp((JSONObject) value));
    }

    @Override
    public void verifyOtp(String challengeId, String code, ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("challengeId", challengeId);
        body.put("code", code);
        jsonRequest("POST", "/v1/2fa/challenges/verify", body, callback, ignored -> Boolean.TRUE);
    }

    @Override
    public void getSmartOtpStatus(ResultCallback<SmartOtpStatus> callback) {
        jsonRequest("GET", "/v1/security/smart-otp", null, callback,
                value -> toSmartOtpStatus((JSONObject) value));
    }

    @Override
    public void configureSmartOtp(String pin, ResultCallback<SmartOtpStatus> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("pin", pin);
        jsonRequest("PUT", "/v1/security/smart-otp", body, callback,
                value -> toSmartOtpStatus((JSONObject) value));
    }

    @Override
    public void setSmartOtpEnabled(boolean enabled, ResultCallback<SmartOtpStatus> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("enabled", enabled);
        jsonRequest("PATCH", "/v1/security/smart-otp", body, callback,
                value -> toSmartOtpStatus((JSONObject) value));
    }

    @Override
    public void completeInitialPasswordChange(String newPassword, ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("newPassword", newPassword);
        jsonRequest("POST", "/v1/security/password-change-complete", body, callback,
                value -> !((JSONObject) value).optBoolean("mustChangePassword", true));
    }

    @Override
    public void listPendingKyc(ResultCallback<List<KycSubmission>> callback) {
        jsonRequest("GET", "/v1/kyc/review?status=SUBMITTED", null, callback, value -> {
            JSONArray array = (JSONArray) value;
            List<KycSubmission> items = new ArrayList<>();
            for (int index = 0; index < array.length(); index++) items.add(toKyc(array.getJSONObject(index)));
            return items;
        });
    }

    @Override
    public void downloadKycImage(String submissionId, ResultCallback<byte[]> callback) {
        withToken(callback, token -> {
            HttpURLConnection connection = open(
                    "GET", "/v1/kyc/submissions/" + submissionId + "/image", token
            );
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw apiError(connection, status);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                copy(input, output);
                return output.toByteArray();
            } finally {
                connection.disconnect();
            }
        });
    }

    @Override
    public void reviewKyc(String submissionId, String decision, String reason,
                          ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("decision", decision);
        body.put("reason", reason);
        jsonRequest("PATCH", "/v1/kyc/submissions/" + submissionId + "/review",
                body, callback, ignored -> Boolean.TRUE);
    }

    private <T> void jsonRequest(String method, String path, Map<String, Object> body,
                                 ResultCallback<T> callback, JsonMapper<T> mapper) {
        withToken(callback, token -> {
            HttpURLConnection connection = open(method, path, token);
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            return mapper.map(responseData(connection));
        });
    }

    private <T> void withToken(ResultCallback<T> callback, NetworkCall<T> call) {
        if (baseUrl.isEmpty()) {
            deliverError(callback, new AppError("API_NOT_CONFIGURED",
                    "API bảo mật chưa được cấu hình.", "BuildConfig.API_BASE_URL is empty", false));
            return;
        }
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            deliverError(callback, new AppError("UNAUTHENTICATED",
                    "Vui lòng đăng nhập lại.", "FirebaseUser is null", false));
            return;
        }
        user.getIdToken(true).addOnSuccessListener(result -> executor.execute(() -> {
            try {
                deliverSuccess(callback, call.execute(result.getToken()));
            } catch (ApiException error) {
                deliverError(callback, error.toAppError());
            } catch (IOException | JSONException error) {
                deliverError(callback, new AppError("NETWORK_ERROR",
                        "Không thể kết nối dịch vụ bảo mật.", error.getMessage(), true));
            } catch (RuntimeException error) {
                deliverError(callback, new AppError("RESPONSE_ERROR",
                        "Phản hồi bảo mật không hợp lệ.", error.getMessage(), false));
            }
        })).addOnFailureListener(error -> deliverError(callback, new AppError(
                "TOKEN_ERROR", "Không thể làm mới phiên đăng nhập.", error.getMessage(), true)));
    }

    private HttpURLConnection open(String method, String path, String token) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(baseUrl + path).toURL().openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Accept", "application/json, image/*");
        connection.setUseCaches(false);
        return connection;
    }

    private static Object responseData(HttpURLConnection connection)
            throws IOException, JSONException, ApiException {
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        String payload = readAll(stream);
        if (status < 200 || status >= 300) throw apiError(payload, status);
        connection.disconnect();
        JSONObject envelope = payload.isEmpty() ? new JSONObject() : new JSONObject(payload);
        return envelope.opt("data");
    }

    private static ApiException apiError(HttpURLConnection connection, int status) throws IOException {
        return apiError(readAll(connection.getErrorStream()), status);
    }

    private static ApiException apiError(String payload, int status) {
        try {
            JSONObject error = new JSONObject(payload).optJSONObject("error");
            return new ApiException(status,
                    error == null ? "HTTP_" + status : error.optString("code", "HTTP_" + status),
                    error == null ? "Dịch vụ đang bận." : error.optString("message", "Dịch vụ đang bận."));
        } catch (JSONException ignored) {
            return new ApiException(status, "HTTP_" + status, "Dịch vụ đang bận.");
        }
    }

    private static KycSubmission toKyc(JSONObject value) {
        return new KycSubmission(
                value.optString("id"), value.optString("ownerId"), value.optString("customerId"),
                value.optString("status", "NOT_SUBMITTED"), value.optString("submittedAt"),
                value.optString("reviewedAt"), value.optString("rejectionReason"),
                value.optBoolean("imageAvailable")
        );
    }

    private static OtpChallenge toOtp(JSONObject value) {
        return new OtpChallenge(
                value.optString("challengeId"), value.optString("purpose"),
                value.optString("expiresAt"), value.optString("resendAt"),
                value.optString("demoCode"), value.optInt("attemptsRemaining")
        );
    }

    private static SmartOtpStatus toSmartOtpStatus(JSONObject value) {
        return new SmartOtpStatus(value.optBoolean("configured"), value.optBoolean("enabled"));
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) output.append(line);
            return output.toString();
        }
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
    }

    private static byte[] prepareKycImage(File image) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(image.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("Invalid camera image");
        int sampleSize = 1;
        while (bounds.outWidth / sampleSize > 1600 || bounds.outHeight / sampleSize > 1600) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        Bitmap bitmap = BitmapFactory.decodeFile(image.getAbsolutePath(), options);
        if (bitmap == null) throw new IOException("Cannot decode camera image");
        try {
            int quality = 85;
            byte[] result;
            do {
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        throw new IOException("Cannot compress camera image");
                    }
                    result = output.toByteArray();
                }
                quality -= 10;
            } while (result.length > 1_500_000 && quality >= 45);
            if (result.length > 2_000_000) throw new IOException("Compressed image is too large");
            return result;
        } finally {
            bitmap.recycle();
        }
    }

    private <T> void deliverSuccess(ResultCallback<T> callback, T value) {
        mainHandler.post(() -> callback.onSuccess(value));
    }

    private <T> void deliverError(ResultCallback<T> callback, AppError error) {
        mainHandler.post(() -> callback.onError(error));
    }

    private interface NetworkCall<T> { T execute(String token) throws IOException, JSONException, ApiException; }
    private interface JsonMapper<T> { T map(Object value) throws JSONException; }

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
