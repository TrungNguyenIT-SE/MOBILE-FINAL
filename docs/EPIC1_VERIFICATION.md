# EPIC 1 — Biên bản kiểm chứng

Ngày kiểm chứng: 25/11/2026.

Bổ sung kiểm chứng Android form: 30/11/2026.

## Phạm vi hoàn thành local

- Authentication, session restore, password recovery và role/status routing.
- Customer dashboard/profile với field allowlist.
- Officer API trên Cloudflare Worker: create/search/update/status.
- Google Identity Toolkit Admin REST và Firestore REST adapter có emulator mode.
- Service-account OAuth JWT ký bằng Web Crypto; credential chỉ đọc từ Worker Secret.
- Tạo CHECKING/SAVING/MORTGAGE, audit và idempotency reservation.
- Firestore Rules deny-by-default, cross-customer isolation, lock/disable flow.
- Android đã bỏ Firebase Functions SDK; gọi HTTPS Worker bằng Firebase ID token.
- Form Officer dùng lịch chọn ngày sinh, hiển thị `dd/MM/yyyy` nhưng chuyển về ISO `yyyy-MM-dd` trước khi gọi Worker; ngày tương lai/ngày không tồn tại bị chặn.
- Số điện thoại Việt Nam dạng `0xxxxxxxxx` được chuẩn hóa sang E.164 `+84xxxxxxxxx`; lỗi email, mật khẩu, họ tên, ngày sinh, điện thoại và địa chỉ hiển thị ngay tại đúng trường.

## Kết quả tự động

| Nhóm | Kết quả | Bằng chứng |
|---|---:|---|
| Worker validation/codec | 5/5 pass | Validation và Firestore REST encode/decode/resource name |
| ESLint Worker | Pass | Không có lỗi lint |
| Runtime dependency audit | 0 vulnerability | `npm audit --omit=dev` |
| Wrangler bundle dry-run | Pass | Bundle khoảng 25 KiB, không cần Node compatibility |
| Live cloud smoke | 3/3 pass | Dev/Staging/Production: login, create/search/update, ba account, LOCKED/DISABLED, cleanup |
| Firestore Rules | 6/6 pass | Guest/self/cross-user/allowlist/role-balance/locked user |
| Worker emulator integration | 1/1 pass | Auth Admin REST, 3 account, race, search/update, isolation, lock, audit |
| Android JVM unit tests | 6/6 pass | `AppError`, `UiState`, `UserSession` |
| Android instrumentation | 4/4 pass sau thay transport | Navigation/role guard trên emulator Android 17/API 37 |
| Android lint | 0 errors, 24 warnings | Không có lỗi chặn build |
| APK/build variants | Pass | Debug, staging và release |
| Android customer input regression | Pass | 14/14 JVM tests, lint, 6/6 connected tests; date picker và `dd/MM/yyyy` xác minh trực quan trên AVD API 36; [Actions run #7](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46334471017) xanh |

Firebase CLI trên Windows vẫn có thể trả mã `1` ở bước shutdown emulator sau khi test đã báo pass và script code 0; assertion không thất bại.

## Acceptance mapping

| Acceptance | Trạng thái local | Kiểm chứng |
|---|---|---|
| Customer không vào officer UI/API | Đạt | Navigation guard + Worker token/role/status check |
| Customer A không xem/sửa Customer B | Đạt | Rules + integration |
| Officer tạo customer và customer thấy ba account | Đạt | Worker/Auth/Firestore emulator integration |
| Officer nhập ngày sinh/số điện thoại Việt Nam trên Android | Đạt | Calendar picker, strict date conversion và phone normalization unit/device evidence |
| Sửa đổi nhạy cảm có actor/time/target | Đạt | Audit assertions |
| Double request không tạo user/account trùng | Đạt | Concurrent idempotency test |

## Còn chờ trước Definition of Done

- [x] Đã đăng nhập Wrangler, upload secrets riêng và deploy Development/Staging/Production; ba `/health` trả HTTP 200 đúng project ngày 25/11/2026.
- [x] Service account tối thiểu quyền và secrets riêng đã cấu hình đủ ba môi trường, không nằm trong Git.
- [x] Firestore Rules/Indexes đã deploy thành công lên Development, Staging và Production.
- [x] Officer đầu tiên đã được tạo/bootstrap riêng trong cả ba environment.
- [x] Live smoke test đạt cả ba environment và tự dọn toàn bộ customer/account test.
- Test lại instrumentation/smoke test trên thiết bị Android vật lý.
- Chạy Android UI end-to-end với Worker cloud và lưu evidence.
- Chạy CI và peer review trên remote repository.

Không cần nâng Firebase Blaze cho kiến trúc EPIC 1 mới.
