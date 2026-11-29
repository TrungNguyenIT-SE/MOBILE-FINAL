# TNBANK Android

TNBANK là ứng dụng mobile banking Android native được xây dựng bằng Java và XML cho đồ án cuối kỳ Mobile Apps Development.

## Trạng thái

EPIC 0 cung cấp nền tảng build được, Material 3, ViewBinding, Navigation, ba môi trường build, UI state, error model, logger, network monitor, unit test, lint và CI.

EPIC 1 đã triển khai vertical slice Authentication/Profile/Role. Firebase Spark giữ Authentication + Firestore; Cloudflare Workers Free đảm nhiệm API đặc quyền. Worker, Rules/Indexes và officer đã triển khai riêng trên Dev/Staging/Production; live smoke create/search/update/status/ba account đạt cả ba môi trường. Không cần Firebase Blaze/Cloud Functions.

EPIC 2 đã có vertical slice eKYC/biometric/OTP trên Android và Worker: consent/camera/selfie, Workers KV Free private storage, officer review, lý do gửi lại, BiometricPrompt và OTP sandbox có TTL/attempt/cooldown/replay protection. Unit, Rules, integration, emulator UI test và deploy Worker/KV Dev/Staging/Production đã đạt; xem `docs/EPIC2_VERIFICATION.md`.

EPIC 3 đã triển khai account management: ba màn hình/thông tin riêng cho Checking/Saving/Mortgage, savings policy có ngày hiệu lực/audit, lịch sử có filter/phân trang, nạp/rút dùng Firestore transaction, idempotency và double-entry ledger. Worker cùng Firestore Rules/Indexes đã deploy Dev/Staging/Production; unit, lint, Rules, integration và 6/6 Android instrumentation tests đạt; xem `docs/EPIC3_VERIFICATION.md`.

## Quyết định đã khóa

- App/bank: TNBANK / TNBANK.
- Application ID production: `com.tnbank.mobile`.
- Ngôn ngữ: Java 17; XML Views.
- `minSdk`: 26.
- `compileSdk`/`targetSdk`: 36.
- Thiết bị: điện thoại Android, portrait; tablet chưa tối ưu trong EPIC 0.
- Kiến trúc: MVVM + Repository + Use Case gọn nhẹ.
- Màu chính: Navy `#0B1F3A`, Teal `#0F766E`, Gold `#F4B942`.
- Typography: system sans/Roboto thông qua Material 3.

## Yêu cầu máy

- Android Studio 2026.1.3 hoặc phiên bản tương thích AGP 9.3.
- JDK 21 để chạy Gradle; source code biên dịch ở Java 17.
- Android SDK Platform 36 và Build Tools 36.0.0.
- Git.

## Thiết lập local

1. Clone repository.
2. Mở project bằng Android Studio và chọn Gradle JDK 21.
3. Cài Android SDK Platform 36 và Build Tools 36.0.0 từ SDK Manager.
4. Tạo `local.properties` nếu Android Studio chưa tự tạo:

   ```properties
   sdk.dir=C\:\\Users\\<username>\\AppData\\Local\\Android\\Sdk
   tnbank.apiBaseUrl.debug=https://tnbank-api-dev.<subdomain>.workers.dev
   ```

5. Chạy kiểm tra nền tảng:

   ```powershell
   .\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleStaging assembleRelease
   ```

6. Cài `app/build/outputs/apk/debug/app-debug.apk` lên emulator/thiết bị API 26+.

### Lưu ý Windows với đường dẫn Unicode

Nếu Gradle/JDK trên máy Windows không xử lý đúng thư mục có dấu, ánh xạ tạm project sang một ký tự ổ đĩa chưa dùng rồi chạy wrapper tại đó:

```powershell
subst N: "E:\Downloads\ĐỒ ÁN CUỐI KÌ MOBILE"
$env:JAVA_HOME = "C:\Users\<username>\.jdks\<jdk-21>"
$env:GRADLE_USER_HOME = "E:\GradleCache" # tùy chọn nếu ổ C thiếu dung lượng
N:
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleStaging assembleRelease
subst N: /D
```

Thay đường dẫn project, JDK và ký tự ổ đĩa theo máy. Không commit `local.properties`; Android Studio sẽ tạo file này theo SDK local.

## Build variants

| Variant | Application ID | Môi trường | Logging |
|---|---|---|---|
| `debug` | `com.tnbank.mobile.debug` | development | verbose |
| `staging` | `com.tnbank.mobile.staging` | staging | verbose |
| `release` | `com.tnbank.mobile` | production | non-verbose |

Firebase configuration được tách theo build type và mỗi variant dùng một Firebase project riêng. Xem [docs/FIREBASE_ENVIRONMENTS.md](docs/FIREBASE_ENVIRONMENTS.md).

## Secret configuration

- Không commit `google-services.json`, `.env`, keystore, `keystore.properties` hoặc API token.
- Tạo secret từ CI secret store hoặc local untracked files.
- Groq key, Cloudflare token và Google service-account JSON chỉ được lưu bằng backend secrets; không đưa vào Android project.
- File mẫu không chứa giá trị thật nằm tại `config/secrets.properties.example`.
- CI nhận Firebase Development config qua repository secret `FIREBASE_DEBUG_GOOGLE_SERVICES_JSON_BASE64`; xem [docs/FIREBASE_ENVIRONMENTS.md](docs/FIREBASE_ENVIRONMENTS.md#cấp-config-cho-github-actions).

## Cấu trúc chính

```text
app/src/main/java/com/tnbank/mobile
|-- core
|   |-- di
|   |-- logging
|   |-- model
|   `-- network
|-- data/firebase
|-- data/remote
|-- domain
|   |-- model
|   `-- repository
`-- ui
    |-- accounts
    |-- auth
    |-- customer
    |-- navigation
    |-- officer
    |-- splash
    `-- MainActivity.java

functions (Cloudflare Worker)
|-- index.js
|-- google-auth.js
|-- firestore-rest.js
|-- validation.js
|-- wrangler.toml
|-- scripts/bootstrap-officer.js
`-- test
```

## Kiểm tra EPIC 1 local

Worker cần Node.js 22; Firebase Emulator cần JDK 21. Từ thư mục `functions`:

```powershell
npm ci
npm test
npm run lint
npm audit --omit=dev
npm run test:rules
npm run test:integration
npx wrangler deploy --dry-run --env=""
```

Xem data contract tại [docs/EPIC1_AUTH_PROFILE_ROLE.md](docs/EPIC1_AUTH_PROFILE_ROLE.md) và cấu hình/deploy miễn phí tại [docs/CLOUDFLARE_WORKER_SETUP.md](docs/CLOUDFLARE_WORKER_SETUP.md).

## Kiểm tra trước PR

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Mỗi PR phải build, test và lint thành công. Xem [CONTRIBUTING.md](CONTRIBUTING.md).

Kết quả xác minh được ghi tại [docs/EPIC0_VERIFICATION.md](docs/EPIC0_VERIFICATION.md) và [docs/EPIC1_VERIFICATION.md](docs/EPIC1_VERIFICATION.md).

Account management và bằng chứng EPIC 3: [docs/EPIC3_VERIFICATION.md](docs/EPIC3_VERIFICATION.md).
