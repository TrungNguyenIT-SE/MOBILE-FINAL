# EPIC 6 — Navigation verification

Ngày xác minh: 29/11/2026.

## Phạm vi triển khai

- Android MapLibre Native 13.7.1 + Fused Location Provider; không cần Google Cloud Billing hoặc Maps API key.
- MapLibre được khởi tạo lazy khi mở màn hình chi nhánh, không tải native map renderer trong luồng khởi động/đăng nhập.
- Basemap dùng OpenFreeMap Liberty vector style làm primary; sau 12 giây hoặc style-load failure tự chuyển CARTO light raster. Cả hai không cần API key; attribution đổi theo provider và mở trang bản quyền OpenStreetMap khi chạm.
- Root cause ngày 30/11/2026: `tile.openstreetmap.org` trả NXDOMAIN trên cả host và AVD, trong khi Internet và các hostname khác vẫn hoạt động. Endpoint này đã bị loại khỏi app thay vì che lỗi bằng background fallback.
- Basemap có loading, provider failover và lỗi/retry riêng; branch/location API error không còn bị đánh đồng với lỗi tile.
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
- Map renderer và route provider tách biệt; Valhalla/self-hosted route có thể thay thế mà không đổi MapLibre UI.
- Demo hiện dùng public Valhalla endpoint có fair-use/rate limit và không có SLA; production nên self-host hoặc dùng provider có SLA.
- MapLibre demo tiles chỉ phù hợp demo/học tập. Production phải chọn tile provider có SLA hoặc self-host, giữ attribution và tuân thủ điều khoản/caching của nguồn dữ liệu.

## Bằng chứng tự động

- Worker unit tests: 24/24 đạt.
- Unit test xác nhận payload route là `pedestrian`, decode polyline6 và final selection dựa trên walking distance.
- Firebase Emulator integration: 1/1 đạt; seed 5 branch, đánh giá 3 route và chọn branch có walking distance ngắn hơn dù không dựa vào thứ tự Haversine.
- Worker ESLint: đạt.
- Android `assembleDebug`, `assembleStaging`, `testDebugUnitTest`, `lintDebug`: đạt sau chuyển đổi MapLibre.
- [GitHub Actions run #5](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46249253109) đạt trên commit `379a530`: Android build/unit/lint, Worker unit/lint và Firebase emulator integration đều xanh.
- Connected instrumentation tests đạt 6/6; debug APK cold-start thành công và `libmaplibre.so` nạp trên emulator x86_64, không có fatal/native crash.
- Regression khởi động màn hình đen trên AVD API 36 đã được sửa bằng cách bỏ fade animation ở root navigation; cold-start hiển thị Login không cần tương tác và 6/6 connected tests vẫn đạt.
- [GitHub Actions run #6](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46250456922) đạt trên commit sửa lỗi `e48957f`.
- Static scan xác nhận không còn `play-services-maps`, `com.google.android.geo.API_KEY`, `MAPS_API_KEY` hoặc `google_maps_key` trong source/config hoạt động.
- Valhalla live smoke trả distance, time và encoded shape cho route đi bộ TP.HCM.
- Worker/Firestore Rules đã deploy Dev/Staging/Production; cloud health và unauthenticated route/branch checks đạt 3/3.

## Quyết định bỏ Google Billing

Google Cloud yêu cầu khoản nạp trước tối thiểu 800.000 VND để kích hoạt Billing account của chủ dự án. Theo quyết định ngày 29/11/2026, EPIC 6 chuyển sang MapLibre Native + OpenStreetMap để giữ dự án miễn phí và không yêu cầu thẻ/API key.

Đã loại bỏ:

- Dependency `play-services-maps`.
- Manifest metadata `com.google.android.geo.API_KEY`.
- `MAPS_API_KEY`, `MAPS_CONFIGURED` và resource `google_maps_key`.
- Hướng dẫn Google billing/key restriction khỏi cấu hình dự án.

Tài liệu tham chiếu:

- MapLibre Android quickstart: https://maplibre.org/maplibre-native/android/examples/getting-started/
- MapLibre Native Android API: https://maplibre.org/maplibre-native/android/api/
- OpenStreetMap tile usage policy: https://operations.osmfoundation.org/policies/tiles/
- Valhalla route API: https://valhalla.github.io/valhalla/api/route/api-reference/

## Manual evidence còn chờ

- [x] OpenFreeMap vector style/tiles, tên đường TP.HCM và marker hiển thị trên authenticated AVD; native HTTP log trả 200.
- Permission allow/deny, location tắt, fallback, nhiều marker, polyline và route-result video.
- Xác nhận attribution hiển thị/mở đúng trang bản quyền; không có request Google Maps hoặc yêu cầu API key.
