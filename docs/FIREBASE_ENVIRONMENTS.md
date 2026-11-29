# Firebase environments

EPIC 0 tách ba build type. Thông tin Firebase thật chưa được commit vì chưa có project credentials.

| Build type | Firebase project | Config path | Trạng thái |
|---|---|---|---|
| debug | `tnbank-c223d` | `app/src/debug/google-services.json` | Đã kiểm tra đúng `com.tnbank.mobile.debug` |
| staging | `tnbank-staging` | `app/src/staging/google-services.json` | Đã kiểm tra đúng `com.tnbank.mobile.staging` |
| release | `tnbank-production` | `app/src/release/google-services.json` | Đã kiểm tra đúng `com.tnbank.mobile` |

Application ID phải đăng ký tương ứng: `com.tnbank.mobile.debug`, `com.tnbank.mobile.staging` và `com.tnbank.mobile`.

Khi tạo Firebase projects:

1. Đăng ký đúng application ID của từng build type.
2. Tải `google-services.json` và đặt đúng path ở bảng trên.
3. Google Services plugin `4.6.0`, Firebase BoM `35.2.0`, Authentication và Firestore đã được bật sau khi đủ config của cả ba build type.
4. Thêm config vào local/CI secret delivery; không commit file môi trường.
5. Dùng Firebase Emulator Suite cho test rule và luồng local khi có thể.

Quy tắc: debug/staging không bao giờ dùng production project; production không chứa seed/test accounts không được kiểm soát.

Kiểm chứng ngày 25/11/2026: ba tác vụ `processDebugGoogleServices`, `processStagingGoogleServices`, `processReleaseGoogleServices` và ba tác vụ assemble đều thành công. Instrumentation test xác nhận debug khởi tạo Firebase project `tnbank-c223d`.

## Cấp config cho GitHub Actions

Workflow chỉ build Debug và không commit `google-services.json`. Tạo chuỗi Base64 một dòng trên Windows:

```powershell
[Convert]::ToBase64String(
    [IO.File]::ReadAllBytes("app\src\debug\google-services.json")
)
```

Trong GitHub repository, vào **Settings → Secrets and variables → Actions → New repository secret** và tạo:

```text
Name: FIREBASE_DEBUG_GOOGLE_SERVICES_JSON_BASE64
Value: <chuỗi Base64 vừa tạo>
```

Workflow sẽ giải mã secret thành `app/src/debug/google-services.json` trước khi chạy Gradle. Không dùng Production config cho CI Debug.
