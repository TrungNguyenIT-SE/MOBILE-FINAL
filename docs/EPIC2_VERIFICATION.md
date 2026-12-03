# EPIC 2 — Biên bản kiểm chứng eKYC, sinh trắc và 2FA

Ngày cập nhật: 02/12/2026.

## Phạm vi đã triển khai

- Officer chụp hoặc chọn từ thư viện ảnh mặt trước và mặt sau CCCD ngay trong form tạo khách hàng. Luồng chọn ảnh dùng document provider, không yêu cầu quyền đọc toàn bộ kho ảnh, hỗ trợ demo trên thiết bị thật và AVD. OCR bundled kiểm tra nhãn/số định danh/chân dung mặt trước và trường cư trú/ngày cấp/cơ quan cấp/MRZ mặt sau; ảnh thường, nhầm mặt và ảnh không đọc được bị chặn on-device.
- Khách hàng trực tiếp hoàn thành active-liveness trước camera; CameraX được khởi tạo nền từ Activity, ưu tiên camera trước và tự fallback sang camera sau/webcam trên AVD chỉ có một camera. Webcam host được hiệu chỉnh mirror theo môi trường giả lập, loading overlay tồn tại đến khi stream thật sự sẵn sàng và timeout chỉ bắt đầu tại trạng thái `STREAMING`. Frame phân tích không bị biến đổi; frame chính diện cuối được MobileFaceNet chuyển thành embedding 128 chiều trên thiết bị.
- Worker xác thực Firebase ID token, role Officer, quyền sở hữu/TTL phiên eKYC, loại ảnh, magic bytes, giới hạn 5 MB và vector khuôn mặt chuẩn hóa.
- Ảnh CCCD lưu trong Workers KV Free private binding; Firestore chỉ giữ key/metadata. Face template nằm trong collection server-only.
- Chỉ khi đủ hai ảnh CCCD và face template, Worker mới tạo Firebase Auth, hồ sơ, các tài khoản được yêu cầu và trạng thái eKYC `APPROVED`; phiên onboarding được consume.
- Giao dịch từ 10 triệu xác thực Smart OTP/SMS OTP trước, sau đó active-liveness và so khớp MobileFaceNet với mẫu eKYC. Luồng demo không phụ thuộc `BIOMETRIC_STRONG`/Class 3; face proof do Worker phát hành vẫn gắn UID, transfer, OTP proof, TTL và one-time consumption.
- OTP sandbox do backend sinh: HMAC-SHA256 với pepper, TTL 5 phút, 5 lần thử, khóa cooldown 30 giây theo UID và marker chống replay.
- Ngưỡng giao dịch lớn nằm trong Worker config `HIGH_VALUE_THRESHOLD_MINOR=10000000` VND.

## Kết quả tự động

| Cổng chất lượng | Kết quả |
|---|---|
| Worker unit | 42/42 pass |
| Worker ESLint | Pass |
| Firestore Rules | 8/8 pass |
| Worker/Auth/Firestore/KV-memory integration | 1/1 pass: eKYC onboarding bắt buộc, face mismatch bị từ chối, OTP phải trước face, proof one-time và atomic ledger |
| Android unit | 23/23 pass, gồm 4 tình huống phân loại nội dung CCCD |
| Android lint | 0 error, 18 warning |
| Android instrumentation API 37 | 8/8 pass, gồm kiểm tra model MobileFaceNet bundled và nén ảnh CCCD ≤ 2 MB trên Android runtime |
| Android OCR smoke với ảnh người dùng cung cấp | 2/2 mặt được nhận đúng trên AVD; ảnh chỉ chép tạm để test và đã xóa, không đưa vào source/Git |
| Worker Development eKYC routes | Deploy version `81bd501e-65ec-4e6e-bf97-a3e98231ba93`; health đúng `tnbank-c223d`, protected route trả 401 khi thiếu token thay vì 404 |
| Debug/Staging/Release build | Pass |
| Worker deploy/health | Dev/Staging/Production deployed; 3/3 health đúng project và ngưỡng |
| Remote Workers KV | 3/3 put/get/delete pass; smoke keys đã xóa |
| Cloud unauthenticated eKYC | 3/3 trả HTTP 401 |

## Bảo mật và giới hạn đã khóa

- `kycEnrollments`, `faceTemplates`, `transferOtpProofs`, `faceVerifications`, `authChallenges` và `challengeConsumptions` bị deny trực tiếp trong Firestore Rules.
- OTP rõ chỉ trả về khi `OTP_DEMO_MODE=true`; Production đặt `false` và sẽ từ chối tạo challenge cho đến khi có provider delivery thật.
- `OTP_PEPPER` là Worker secret tối thiểu 32 ký tự, không nằm trong Android/Git/Firestore.
- ML Kit chịu trách nhiệm phát hiện khuôn mặt/tư thế, không nhận diện danh tính. MobileFaceNet tạo descriptor và Worker thực hiện cosine matching với ngưỡng `0.72`.
- Đây là giải pháp demo học thuật, chưa bao gồm PAD/certification chống ảnh/video giả mạo hoặc kiểm định sinh trắc theo tiêu chuẩn ngân hàng thương mại.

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
