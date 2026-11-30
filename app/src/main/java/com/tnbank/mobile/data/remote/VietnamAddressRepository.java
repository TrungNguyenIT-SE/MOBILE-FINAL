package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;

import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.AdministrativeUnit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;

/** Danh mục địa chỉ Việt Nam theo mô hình hành chính hai cấp áp dụng từ 01/07/2025. */
public final class VietnamAddressRepository {
    private static final String API_BASE = "https://provinces.open-api.vn/api/v2";
    private static final int TIMEOUT_MILLIS = 15_000;
    private static final List<AdministrativeUnit> PROVINCES = Collections.unmodifiableList(Arrays.asList(
            unit(1,"Thành phố Hà Nội"), unit(4,"Tỉnh Cao Bằng"), unit(8,"Tỉnh Tuyên Quang"),
            unit(11,"Tỉnh Điện Biên"), unit(12,"Tỉnh Lai Châu"), unit(14,"Tỉnh Sơn La"),
            unit(15,"Tỉnh Lào Cai"), unit(19,"Tỉnh Thái Nguyên"), unit(20,"Tỉnh Lạng Sơn"),
            unit(22,"Tỉnh Quảng Ninh"), unit(24,"Tỉnh Bắc Ninh"), unit(25,"Tỉnh Phú Thọ"),
            unit(31,"Thành phố Hải Phòng"), unit(33,"Tỉnh Hưng Yên"), unit(37,"Tỉnh Ninh Bình"),
            unit(38,"Tỉnh Thanh Hóa"), unit(40,"Tỉnh Nghệ An"), unit(42,"Tỉnh Hà Tĩnh"),
            unit(44,"Tỉnh Quảng Trị"), unit(46,"Thành phố Huế"), unit(48,"Thành phố Đà Nẵng"),
            unit(51,"Tỉnh Quảng Ngãi"), unit(52,"Tỉnh Gia Lai"), unit(56,"Tỉnh Khánh Hòa"),
            unit(66,"Tỉnh Đắk Lắk"), unit(68,"Tỉnh Lâm Đồng"), unit(75,"Tỉnh Đồng Nai"),
            unit(79,"Thành phố Hồ Chí Minh"), unit(80,"Tỉnh Tây Ninh"), unit(82,"Tỉnh Đồng Tháp"),
            unit(86,"Tỉnh Vĩnh Long"), unit(91,"Tỉnh An Giang"), unit(92,"Thành phố Cần Thơ"),
            unit(96,"Tỉnh Cà Mau")
    ));

    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, List<AdministrativeUnit>> wardCache = new ConcurrentHashMap<>();

    public List<AdministrativeUnit> provinces() { return PROVINCES; }

    public void loadWards(int provinceCode, ResultCallback<List<AdministrativeUnit>> callback) {
        List<AdministrativeUnit> cached = wardCache.get(provinceCode);
        if (cached != null) {
            mainHandler.post(() -> callback.onSuccess(cached));
            return;
        }
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) URI.create(
                        API_BASE + "/p/" + provinceCode + "?depth=2").toURL().openConnection();
                connection.setConnectTimeout(TIMEOUT_MILLIS);
                connection.setReadTimeout(TIMEOUT_MILLIS);
                connection.setRequestProperty("Accept", "application/json");
                if (connection.getResponseCode() != 200) throw new IllegalStateException("HTTP " + connection.getResponseCode());
                StringBuilder json = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) json.append(line);
                }
                JSONArray values = new JSONObject(json.toString()).getJSONArray("wards");
                List<AdministrativeUnit> wards = new ArrayList<>();
                for (int index = 0; index < values.length(); index++) {
                    JSONObject value = values.getJSONObject(index);
                    wards.add(new AdministrativeUnit(value.getInt("code"), value.getString("name")));
                }
                List<AdministrativeUnit> result = Collections.unmodifiableList(wards);
                wardCache.put(provinceCode, result);
                mainHandler.post(() -> callback.onSuccess(result));
            } catch (Exception error) {
                AppError appError = new AppError("ADDRESS_CATALOG_UNAVAILABLE",
                        "Không thể tải danh sách phường/xã. Vui lòng kiểm tra Internet và thử lại.",
                        error.getMessage(), true);
                mainHandler.post(() -> callback.onError(appError));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static AdministrativeUnit unit(int code, String name) {
        return new AdministrativeUnit(code, name);
    }
}
