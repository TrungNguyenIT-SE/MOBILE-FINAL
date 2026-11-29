# EPIC 2 — Biên bản kiểm chứng eKYC, sinh trắc và 2FA

Ngày cập nhật: 25/11/2026.

## Phạm vi đã triển khai

- Customer đọc consent trước khi ứng dụng xin quyền camera.
- Chụp selfie bằng camera hệ thống, xem lại và chỉ gửi sau khi xác nhận consent.
- Worker xác thực Firebase ID token, kiểm tra role/status, loại ảnh, magic bytes và giới hạn 5 MB.
- Ảnh được Android nén JPEG tối đa khoảng 2 MB rồi lưu trong Workers KV Free private binding; Firestore chỉ giữ key/metadata, không có public URL.
- Customer xem trạng thái mới nhất và lý do `REJECTED`/`RESUBMISSION_REQUIRED`.
- Officer xem hàng đợi, tải ảnh qua API có authorization và approve/reject/request resubmission; quyết định có audit.
- Android BiometricPrompt dùng biometric hoặc device credential cho step-up cục bộ.
- OTP sandbox do backend sinh: HMAC-SHA256 với pepper, TTL 5 phút, 5 lần thử, khóa cooldown 30 giây theo UID và marker chống replay.
- Ngưỡng giao dịch lớn nằm trong Worker config `HIGH_VALUE_THRESHOLD_MINOR=10000000` VND.

## Kết quả tự động

| Cổng chất lượng | Kết quả |
|---|---|
| Worker unit | 9/9 pass |
| Worker ESLint | Pass |
| Firestore Rules | 7/7 pass; Firebase CLI Windows trả mã 1 khi shutdown emulator sau khi test đã pass |
| Worker/Auth/Firestore/KV-memory integration | 1/1 pass: invalid MIME, guest/cross-customer denial, upload → resubmission → approve; OTP cooldown/wrong/correct/replay |
| Android unit | Pass |
| Android lint | 0 error, 18 warning |
| Android instrumentation API 37 | 5/5 pass |
| Debug/Staging/Release build | Pass |
| Worker deploy/health | Dev/Staging/Production deployed; 3/3 health đúng project và ngưỡng |
| Remote Workers KV | 3/3 put/get/delete pass; smoke keys đã xóa |
| Cloud unauthenticated eKYC | 3/3 trả HTTP 401 |

## Bảo mật và giới hạn đã khóa

- `kycSubmissions`, `authChallenges`, `challengeConsumptions` bị deny trực tiếp trong Firestore Rules.
- OTP rõ chỉ trả về khi `OTP_DEMO_MODE=true`; Production đặt `false` và sẽ từ chối tạo challenge cho đến khi có provider delivery thật.
- `OTP_PEPPER` là Worker secret tối thiểu 32 ký tự, không nằm trong Android/Git/Firestore.
- BiometricPrompt xác minh người dùng với phần cứng/khóa màn hình của thiết bị; đây không phải face matching server-side.
- Face verification cho giao dịch giá trị cao và việc chỉ commit ledger sau proof 2FA sẽ được nối trong EPIC 4, vì EPIC 2 hiện chưa có transaction/ledger để commit.

## Cloud deployment

Đã tạo ba namespace KV Free riêng ngày 28/11/2026 và bind bằng tên `KYC_IMAGES`:

- `tnbank-kyc-dev`
- `tnbank-kyc-staging`
- `tnbank-kyc-production`

`OTP_PEPPER` ngẫu nhiên riêng đã upload bằng Worker Secret cho từng environment. Worker Dev/Staging/Production đã deploy; ba `/health` trả đúng Firebase project và `highValueThresholdMinor=10000000`.

Remote KV smoke đã ghi/đọc/xóa một khóa riêng ở từng namespace và đạt 3/3. Endpoint `/v1/kyc/me` trên cả ba Worker trả HTTP 401 khi thiếu Firebase ID token.

Production đặt `OTP_DEMO_MODE=false`; challenge production bị từ chối cho đến khi có delivery provider thật. Development/Staging dùng sandbox được ghi rõ khi demo.

## Evidence thủ công còn thiếu

- Camera permission denied/allowed, capture và preview trên emulator hoặc thiết bị.
- BiometricPrompt với fingerprint/face đã enroll trên AVD hoặc thiết bị thật.
- Customer submit và Officer review trên Worker/KV cloud.
- Firestore Rules EPIC 2/3 đã được redeploy tường minh thành công lên Development, Staging và Production ngày 28/11/2026.
- Thiết bị Android thật và peer review theo Product Definition of Done.
