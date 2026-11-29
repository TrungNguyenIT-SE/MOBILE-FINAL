# EPIC 5 — Utilities verification

Ngày xác minh: 28/11/2026.

## Phạm vi triển khai

- Điện/nước: EVN HCMC, EVN Hà Nội, SAWACO và HAWACOM; tra cứu hóa đơn demo xác định theo provider + customer code.
- Nạp điện thoại: Viettel, VinaPhone, MobiFone với mệnh giá catalog.
- Chuyến bay, phim/suất chiếu, khách sạn/phòng và e-commerce: catalog demo có giá do backend kiểm soát.
- Một flow tài chính thống nhất: chọn Checking → chọn dịch vụ → confirmation → OTP gắn `orderId` → atomic debit/ledger → receipt.
- Lịch sử `utilityOrders` lưu order, transaction ID, provider, target, amount, status và thời gian.
- Provider callback ký HMAC hỗ trợ `FAILED/REVERSED`; order đã debit được hoàn tiền bằng reversal transaction và hai ledger entries cân bằng.

## Security và invariants

- Android không gửi giá tùy ý: Worker đối chiếu item/giá với catalog hoặc kết quả bill lookup.
- OTP có TTL, attempts, owner, purpose `UTILITY_ORDER`, target ID và consumption marker.
- `requestId` bất biến; retry prepare/commit trả lại cùng order/receipt.
- Client bị Firestore Rules chặn đọc/ghi trực tiếp `utilityOrders` và `utilityProviderEvents`.
- Callback dùng `timestamp.rawBody`, HMAC-SHA256, cửa sổ 5 phút và event ID chống replay.

## Bằng chứng tự động

- Worker unit tests: 20/20 đạt.
- ESLint: đạt.
- Firebase Emulator integration: đạt 1/1 kịch bản end-to-end.
- Integration xác minh sai giá bị từ chối mà số dư không đổi; bill payment và e-commerce order hoàn thành tới receipt; ledger cân bằng; commit retry không trùng; callback giả trả 401; reversal hoàn lại đúng số dư; lịch sử trả ít nhất hai order.
- Android `assembleDebug` và `testDebugUnitTest`: thành công.

## Triển khai và cloud smoke

- Worker Dev/Staging/Production đã deploy.
- Firestore Rules compile và deploy thành công lên cả ba Firebase project.
- Health smoke đạt 3/3; catalog không xác thực và provider callback chữ ký giả đều trả 401 ở cả ba môi trường.

## Manual evidence còn cần

- Ghi hình từng tab/category trên emulator với customer có Checking balance.
- Ghi bill lookup → confirmation → OTP → receipt và một catalog order → receipt.
- Production giữ `OTP_DEMO_MODE=false`, vì vậy phải có OTP provider thật trước khi demo production có thanh toán.
