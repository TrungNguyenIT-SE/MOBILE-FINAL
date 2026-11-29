# Xác minh EPIC 0

Ngày xác minh: 25/11/2026.

Branding và package được đổi đồng bộ sang TNBANK ngày 25/11/2026, sau đó clean build và kiểm tra runtime lại toàn bộ.

## Phạm vi đã hoàn thành

- Branding TNBANK, logo vector, bảng màu Navy/Teal/Gold và Material typography.
- Android native Java/XML với application ID production cố định `com.tnbank.mobile`.
- `minSdk 26`, `compileSdk 36`, `targetSdk 36`, giao diện điện thoại portrait.
- Ba build type độc lập: `debug`, `staging`, `release`.
- ViewBinding, Navigation Component, Material theme.
- Nền tảng `UiState`, `AppError`, logger, network monitor và application container.
- Git repository nhánh `main`, quy ước nhánh, `.gitignore`, PR/issue templates và CI workflow.
- README về thiết lập local, secret và lệnh kiểm tra.

## Bằng chứng tự động

Lệnh đã chạy bằng JDK 21, Android SDK Platform 36 và Gradle Wrapper 9.5.0:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleStaging assembleRelease --console=plain
```

Kết quả:

- Gradle: `BUILD SUCCESSFUL`.
- Unit test: 4/4 passed, 0 failures, 0 errors, 0 skipped.
- Instrumentation test: 2/2 passed trên AVD Android 17, API 37, gồm kiểm tra application ID và Firebase Development project.
- Android Lint: 0 errors; các cảnh báo còn lại là cảnh báo phiên bản mới hơn, portrait theo yêu cầu, và tối ưu tài nguyên không chặn build.
- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- APK staging: `app/build/outputs/apk/staging/app-staging.apk`.
- APK release unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`.

Report local được sinh tại:

- `app/build/reports/tests/testDebugUnitTest/index.html`.
- `app/build/reports/lint-results-debug.html`.
- `app/build/reports/tnbank-login.png`.

## Bằng chứng runtime

- Emulator boot thành công và nhận APK debug bằng `adb install -r`.
- Cold start `com.tnbank.mobile.debug/com.tnbank.mobile.ui.MainActivity` trả về `Status: ok`.
- Sau splash, activity vẫn ở trạng thái `topResumedActivity` và hierarchy chứa tiêu đề `Đăng nhập`, ô Email, ô Mật khẩu và nút Tiếp tục.
- Logcat lọc `AndroidRuntime:E` không có fatal exception.
- `connectedDebugAndroidTest`: `BUILD SUCCESSFUL`, 2/2 test passed; `FirebaseApp` dùng project `tnbank-c223d`.

## Việc phụ thuộc hệ thống bên ngoài

- Firebase: ba project/config dev/staging/prod, Google Services Plugin, Authentication SDK và Firestore SDK đã tích hợp; luồng Auth/Firestore nghiệp vụ được triển khai trong EPIC 1.
- CI: workflow đã cấu hình; trạng thái xanh trên `main` chỉ có thể xác nhận sau khi tạo GitHub remote và push commit.
- Clean clone: wrapper/local build đã đạt; cần commit/push rồi clone mới để kiểm chứng acceptance này đúng nghĩa.

Không đưa API key Groq, Cloudflare, Firebase credential hoặc keystore vào repository.
