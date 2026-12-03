# EPIC 5B - Kiến trúc Utilities & Payments as-built

## Phạm vi

EPIC 5B cung cấp sáu luồng sandbox riêng: hóa đơn, nạp điện thoại, máy bay, phim, khách sạn và mua sắm. Android chỉ thu thập lựa chọn và hiển thị trạng thái. Cloudflare Worker định giá lại, xác thực ownership, điều phối OTP/face proof, giữ tài nguyên và chuyển trạng thái. Firestore là nguồn sự thật cho order, payment, hold, lock, event, transaction và ledger.

## Luồng chuẩn

```text
Khám phá/nhập yêu cầu
  -> chọn catalog server-side
  -> kiểm tra chi tiết
  -> quote/hold có TTL
  -> tạo order PENDING_2FA
  -> OTP hoặc Smart OTP
  -> active-liveness + face match nếu >= 10.000.000 VND
  -> TNBANK commit hoặc phát hành VNPay Payment URL
  -> pending/result
  -> receipt/order detail lấy lại từ server
```

Android không coi Return URL là bằng chứng thanh toán. App Link chỉ lấy `orderId` sau khi kiểm tra HTTPS, host và path; màn kết quả gọi API có Firebase ID token. Khi order VNPay còn pending, màn hình poll mỗi 4 giây khi ở foreground và dừng khi background/terminal.

## State machine

```text
DRAFT -> HELD/QUOTED -> PENDING_2FA
PENDING_2FA -> COMPLETED                         (TNBANK)
PENDING_2FA -> PAYMENT_PENDING                    (VNPay)
PENDING_2FA -> CANCELLED
PAYMENT_PENDING -> COMPLETED                      (IPN/QueryDR success + fulfillment)
PAYMENT_PENDING -> FAILED                         (provider confirms plain failure)
PAYMENT_PENDING -> REFUND_PENDING                 (paid/review but fulfillment unsafe)
PAYMENT_PENDING -> CANCELLED                      (only before provider effect)
COMPLETED -> REVERSED/REFUND_PENDING              (separate audited compensation)
```

Chỉ Worker được chuyển state. Mỗi mutation dùng server time, owner/actor, event và idempotency key. Client write vào order/payment/hold/lock/proof/ledger bị Firestore Rules từ chối.

## Security binding

OTP và face proof được bind với:

```text
uid + orderId + pricingSnapshotHash + amountMinor + currency
+ paymentMethod + expiresAt
```

Proof có TTL, chỉ dùng một lần và được consume cùng transaction khi debit nội bộ hoặc phát hành VNPay URL. Đổi owner, item, amount, snapshot hoặc phương thức thanh toán làm proof cũ không hợp lệ.

## Hold và chống oversell

| Domain | Hold | Lock | TTL |
|---|---|---|---:|
| Movie | `seatHolds` | `movieSeatLocks` | 5 phút |
| Flight | `bookingHolds` | `flightInventoryLocks` | 10 phút |
| Hotel | `bookingHolds` | `roomNightLocks` | 10 phút |
| Shopping | `inventoryHolds` | `inventoryUnitLocks` | 10 phút |

Worker đọc lock theo thứ tự ổn định trong Firestore transaction. Lock hết hạn có thể được thay thế; lock `FULFILLED` không được chiếm lại. Cancel idempotent chuyển hold/lock sang released. Nếu VNPay báo đã trả nhưng hold không còn an toàn, order đi `REFUND_PENDING`, không giả vờ hoàn tất dịch vụ.

## VNPay trust boundary

- Payment URL chỉ được ký ở Worker bằng HMACSHA512.
- Android chỉ mở chính xác `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html` bằng Custom Tabs.
- Return endpoint không cập nhật trạng thái tài chính.
- IPN hợp lệ là nguồn chính; QueryDR là đường đối soát.
- Worker kiểm signature, merchant, `txnRef`, amount x100 và terminal code.
- Code có khả năng đã trừ/đảo tiền đi manual review/`REFUND_PENDING`.
- Secret không nằm trong APK, Git, log hoặc response.

## Data contract

- Tiền: `long amountMinor`, VND nguyên; chỉ adapter VNPay nhân 100.
- Timestamp: UTC/Firestore Timestamp; Android hiển thị theo `Asia/Ho_Chi_Minh`.
- `pricingSnapshot` và `lineItemsSnapshot` bất biến sau confirmation.
- Catalog demo có ID ổn định, `status`, `environment`, `updatedAt` và nhãn `SANDBOX`.
- Receipt che PII và chỉ trả dữ liệu thuộc owner.

## Migration và rollback

1. Đọc tương thích order cũ thiếu payment/hold metadata bằng default an toàn.
2. Không backfill balance hoặc ledger từ client.
3. Backfill metadata phải chạy dry-run, idempotent và không đổi transaction lịch sử.
4. Feature flag chỉ đổi entry UI; order pending vẫn mở bằng order-detail route mới.
5. Rollback không xóa hold/payment/event/receipt và không tái tạo order đã có.

## Error contract

Các lỗi nghiệp vụ chuẩn: `VALIDATION_ERROR`, `QUOTE_EXPIRED`, `HOLD_EXPIRED`, `RESOURCE_UNAVAILABLE`, `AUTH_REQUIRED`, `FACE_REQUIRED`, `PAYMENT_PENDING`, `PAYMENT_FAILED`, `ORDER_ALREADY_PAID`, `RATE_LIMITED`. Android hiển thị thông báo tiếng Việt và chỉ cho retry khi thao tác an toàn/idempotent.

