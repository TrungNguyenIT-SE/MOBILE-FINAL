# EPIC 6 — Navigation verification

Ngày xác minh: 28/11/2026.

## Phạm vi triển khai

- Android Google Maps SDK + Fused Location Provider.
- Xin `ACCESS_FINE_LOCATION` khi mở màn hình, có rationale, từ chối vẫn dùng fallback trung tâm TP.HCM.
- Nhận biết location service đang tắt và mở màn hình Settings; xử lý null/current-location error.
- Branch được nạp qua Worker từ collection `branches`; lần truy cập đầu Worker seed idempotent năm branch demo vào Firestore.
- Marker người dùng và nhiều branch; camera bounds tự bao quát dữ liệu.
- Backend dùng Haversine để chọn ba ứng viên gần, không dùng kết quả đó làm quyết định cuối.
- Worker gọi Valhalla với `costing=pedestrian`, so sánh walking distance rồi chọn branch ngắn nhất.
- Android vẽ polyline, hiển thị km và số phút dự kiến; retry khi route API/network lỗi.

## Data và trust boundary

- Client không được đọc/ghi trực tiếp `branches`; Firestore Rules chặn collection và dữ liệu đi qua Worker.
- Chỉ gửi latitude/longitude hiện tại khi người dùng mở màn hình và bấm tìm route; không tracking nền.
- Route provider ở backend nên có thể thay thế bằng Google Routes/self-hosted Valhalla mà không đổi Android.
- Demo hiện dùng public Valhalla endpoint có fair-use/rate limit và không có SLA; production nên self-host hoặc dùng provider có SLA.

## Bằng chứng tự động

- Worker unit tests: 24/24 đạt.
- Unit test xác nhận payload route là `pedestrian`, decode polyline6 và final selection dựa trên walking distance.
- Firebase Emulator integration: 1/1 đạt; seed 5 branch, đánh giá 3 route và chọn branch có walking distance ngắn hơn dù không dựa vào thứ tự Haversine.
- Worker ESLint: đạt.
- Android `assembleDebug`, `testDebugUnitTest`, `lintDebug`: đạt.
- Valhalla live smoke trả distance, time và encoded shape cho route đi bộ TP.HCM.
- Worker/Firestore Rules đã deploy Dev/Staging/Production; cloud health và unauthenticated route/branch checks đạt 3/3.

## Cấu hình Google Maps còn cần từ chủ dự án

Google Maps SDK yêu cầu Google Cloud project có billing và API key. Không tạo hoặc nhúng key giả vào Git.

1. Bật **Maps SDK for Android** trong Google Cloud Console.
2. Tạo Android-restricted API key, chỉ cho phép Maps SDK for Android.
3. Thêm application `com.tnbank.mobile.debug` với debug SHA-1 từ `./gradlew signingReport`.
4. Thêm vào file local, không commit: `MAPS_API_KEY=...` trong `local.properties`.
5. Sync/build lại và chạy AVD có Google APIs/Play Store.
6. Đặt quota/budget alert trước khi manual smoke.

Debug SHA-1 hiện tại: `90:51:9B:F5:BF:58:04:33:68:DE:9E:D9:0B:B3:17:41:26:22:B7:AC`.

Tài liệu tham chiếu:

- Google Maps Android setup: https://developers.google.com/maps/documentation/android-sdk/get-api-key
- Google Maps usage/billing: https://developers.google.com/maps/documentation/android-sdk/usage-and-billing
- Valhalla route API: https://valhalla.github.io/valhalla/api/route/api-reference/

## Manual evidence còn chờ

- Google Maps key hợp lệ, map tiles và marker trên emulator/device.
- Permission allow/deny, location tắt, fallback, nhiều marker, polyline và route-result video.
- Xác nhận quota/budget alert và API-key restriction trên Google Cloud Console.
