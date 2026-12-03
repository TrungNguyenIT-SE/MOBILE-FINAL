package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.AccountDetail;
import com.tnbank.mobile.domain.model.AccountTransaction;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.TransactionPage;
import com.tnbank.mobile.domain.repository.AccountRepository;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudflareAccountRepository implements AccountRepository {
    private static final int TIMEOUT_MILLIS = 20_000;
    private final FirebaseAuth auth;
    private final String baseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CloudflareAccountRepository(FirebaseAuth auth, String baseUrl) {
        this.auth = auth;
        String value = baseUrl == null ? "" : baseUrl.trim();
        this.baseUrl = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    @Override
    public void loadAccount(String accountId, ResultCallback<AccountDetail> callback) {
        request("GET", "/v1/accounts/" + encode(accountId), null, callback,
                value -> toAccountDetail((JSONObject) value));
    }

    @Override
    public void loadTransactions(String accountId, String type, String status, String from, String to,
                                 String cursor, ResultCallback<TransactionPage> callback) {
        StringBuilder path = new StringBuilder("/v1/accounts/").append(encode(accountId))
                .append("/transactions?type=").append(encode(type))
                .append("&status=").append(encode(status));
        if (!from.isEmpty()) path.append("&from=").append(encode(from));
        if (!to.isEmpty()) path.append("&to=").append(encode(to));
        if (!cursor.isEmpty()) path.append("&cursor=").append(encode(cursor));
        request("GET", path.toString(), null, callback,
                value -> toTransactionPage((JSONObject) value));
    }

    @Override
    public void deposit(String accountId, long amountMinor, String requestId,
                        ResultCallback<Boolean> callback) {
        moneyOperation(accountId, "deposit", amountMinor, requestId, callback);
    }

    @Override
    public void withdraw(String accountId, long amountMinor, String requestId,
                         ResultCallback<Boolean> callback) {
        moneyOperation(accountId, "withdraw", amountMinor, requestId, callback);
    }

    @Override
    public void openAdditionalAccounts(List<String> accountTypes, String challengeId,
                                       ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("accountTypes", accountTypes);
        body.put("challengeId", challengeId);
        request("POST", "/v1/accounts/open", body, callback, ignored -> Boolean.TRUE);
    }

    @Override
    public void createSavingsPolicy(int annualInterestBps, String effectiveFrom, String requestId,
                                    ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("annualInterestBps", annualInterestBps);
        body.put("effectiveFrom", effectiveFrom);
        body.put("requestId", requestId);
        request("POST", "/v1/savings/policies", body, callback, ignored -> Boolean.TRUE);
    }

    private void moneyOperation(String accountId, String operation, long amountMinor, String requestId,
                                ResultCallback<Boolean> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("amountMinor", amountMinor);
        body.put("requestId", requestId);
        request("POST", "/v1/accounts/" + encode(accountId) + "/" + operation,
                body, callback, ignored -> Boolean.TRUE);
    }

    private <T> void request(String method, String path, Map<String, Object> body,
                             ResultCallback<T> callback, JsonMapper<T> mapper) {
        if (baseUrl.isEmpty()) {
            deliverError(callback, new AppError("API_NOT_CONFIGURED",
                    "API tài khoản chưa được cấu hình.", "BuildConfig.API_BASE_URL is empty", false));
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
                deliverSuccess(callback, mapper.map(execute(method, path, body, result.getToken())));
            } catch (ApiException error) {
                deliverError(callback, error.toAppError());
            } catch (IOException | JSONException error) {
                deliverError(callback, new AppError("NETWORK_ERROR",
                        "Không thể kết nối dịch vụ tài khoản.", error.getMessage(), true));
            } catch (RuntimeException error) {
                deliverError(callback, new AppError("RESPONSE_ERROR",
                        "Phản hồi tài khoản không hợp lệ.", error.getMessage(), false));
            }
        })).addOnFailureListener(error -> deliverError(callback, new AppError(
                "TOKEN_ERROR", "Không thể làm mới phiên đăng nhập.", error.getMessage(), true)));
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
            try (OutputStream output = connection.getOutputStream()) {
                output.write(new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        String responseBody = readAll(stream);
        connection.disconnect();
        JSONObject envelope = responseBody.isEmpty() ? new JSONObject() : new JSONObject(responseBody);
        if (status < 200 || status >= 300) {
            JSONObject error = envelope.optJSONObject("error");
            throw new ApiException(status,
                    error == null ? "HTTP_" + status : error.optString("code", "HTTP_" + status),
                    error == null ? "Dịch vụ đang bận." :
                            error.optString("message", "Dịch vụ đang bận."));
        }
        return envelope.opt("data");
    }

    private static AccountDetail toAccountDetail(JSONObject value) {
        BankAccount account = new BankAccount(
                value.optString("id"), value.optString("accountNumber"), value.optString("type"),
                value.optString("currency", "VND"), value.optString("status"),
                value.optLong("balanceMinor")
        );
        return new AccountDetail(account, value.optInt("annualInterestBps"),
                value.optString("interestEffectiveFrom"),
                value.optLong("estimatedMonthlyProfitMinor"),
                value.optLong("outstandingPrincipalMinor"),
                value.optLong("scheduledPaymentMinor"), value.optString("paymentFrequency"),
                value.optString("nextDueDate"));
    }

    private static TransactionPage toTransactionPage(JSONObject value) throws JSONException {
        List<AccountTransaction> transactions = new ArrayList<>();
        JSONArray items = value.optJSONArray("items");
        if (items != null) {
            for (int index = 0; index < items.length(); index++) {
                JSONObject item = items.getJSONObject(index);
                transactions.add(new AccountTransaction(
                        item.optString("id"), item.optString("type"), item.optLong("amountMinor"),
                        item.optString("currency", "VND"), item.optString("status"),
                        item.optString("createdAt"), item.optLong("balanceAfterMinor"),
                        item.optString("direction"), item.optString("counterpartyName"),
                        item.optString("counterpartyAccountMasked"), item.optString("note")
                ));
            }
        }
        return new TransactionPage(transactions, value.optString("nextCursor"));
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

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8.name())
                    .replace("+", "%20");
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is unavailable", impossible);
        }
    }

    private <T> void deliverSuccess(ResultCallback<T> callback, T value) {
        mainHandler.post(() -> callback.onSuccess(value));
    }

    private <T> void deliverError(ResultCallback<T> callback, AppError error) {
        mainHandler.post(() -> callback.onError(error));
    }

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
