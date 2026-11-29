# EPIC 3 — Account management verification

Ngày xác minh: 28/11/2026  
Phạm vi: Android Java/XML, Cloudflare Worker, Firebase Authentication/Firestore trên gói Spark.

## 1. Kết quả sản phẩm

EPIC 3 đã hoàn tất vertical slice local/emulator và đã deploy Worker lên cả ba môi trường. Customer có thể mở từng tài khoản từ dashboard; nội dung được tách theo đúng loại tài khoản:

- Checking: số tài khoản, trạng thái, số dư, lịch sử, nạp và rút.
- Saving: số dư, lãi suất đang hiệu lực, ngày hiệu lực và lợi nhuận ước tính mỗi tháng.
- Mortgage: dư nợ gốc, khoản trả định kỳ, tần suất `MONTHLY`/`BIWEEKLY`, số kỳ mỗi năm và ngày đến hạn tiếp theo.
- Officer: tạo chính sách lãi suất theo basis point (bps) và ngày hiệu lực; mỗi thay đổi sinh audit log.

Màn hình có loading, error/retry, empty history và trạng thái mutation. Guest hoặc sai role bị đưa về màn hình phù hợp trước khi repository gọi API.

## 2. Quy tắc nghiệp vụ đã khóa

| Quy tắc | Giá trị/thuật toán |
|---|---|
| Tiền tệ | VND nguyên, không dùng `double` để lưu số tiền |
| Lãi Saving | `floor(balanceMinor × annualInterestBps / 120000)` |
| Bậc lãi suất | 0–5000 bps, ngày hiệu lực ISO `YYYY-MM-DD` hợp lệ theo lịch |
| Nạp tối đa/lần | 100.000.000 VND |
| Rút tối đa/lần | 20.000.000 VND |
| Rút tối đa/ngày | 50.000.000 VND |
| Tài khoản được nạp/rút | Chỉ Checking ở trạng thái `ACTIVE` |
| Phân trang lịch sử | Tối đa 20 mục/trang; Worker quét tối đa 50 bản ghi mỗi lượt để áp dụng filter |
| Múi giờ hiển thị | `Asia/Ho_Chi_Minh` |
| Mortgage monthly/biweekly | 12/26 kỳ mỗi năm |

Backend đọc hạn mức từ biến môi trường, vì vậy client không thể tăng hạn mức. Android chỉ kiểm tra sớm để cải thiện UX; Worker luôn kiểm tra lại.

## 3. API Worker

| Method | Endpoint | Role | Mục đích |
|---|---|---|---|
| `GET` | `/v1/accounts` | Customer | Danh sách tài khoản thuộc customer |
| `GET` | `/v1/accounts/{id}` | Customer owner | Chi tiết theo loại tài khoản |
| `GET` | `/v1/accounts/{id}/transactions` | Customer owner | Lịch sử, cursor, type/status/from/to filter |
| `POST` | `/v1/accounts/{id}/deposit` | Customer owner | Nạp Checking |
| `POST` | `/v1/accounts/{id}/withdraw` | Customer owner | Rút Checking |
| `POST` | `/v1/savings/policies` | Officer | Tạo lãi suất có ngày hiệu lực và audit |

Mọi endpoint nghiệp vụ xác minh Firebase ID token. Account detail/history đối chiếu `ownerId`; không nhận owner hoặc balance từ client.

## 4. Tính nhất quán và bảo mật dữ liệu

Deposit/withdraw chạy trong Firestore transaction:

1. Đọc account và `operationKeys/{requestId}` trong cùng transaction.
2. Trả lại kết quả cũ nếu request hợp lệ bị gửi lặp; từ chối nếu key được dùng cho thao tác khác.
3. Kiểm tra owner, loại/trạng thái account, số dư và hạn mức server-side.
4. Commit nguyên tử account balance, transaction, hai ledger entry và operation key.
5. Retry tối đa ba lần khi Firestore trả conflict/`ABORTED`.

Mỗi giao dịch sinh hai bút toán cùng số tiền, một phía Customer và một phía `SYSTEM_CASH`, với hướng CREDIT/DEBIT đối ứng. Integration test khẳng định tổng có dấu bằng 0. Firestore Rules chặn client đọc/ghi trực tiếp `transactions`, `ledgerEntries`, `savingsPolicies` và `mortgageSchedules`; balance chỉ được Worker service account cập nhật.

OTP/face proof cho giao dịch tài chính được nối vào transaction ở EPIC 4 theo kế hoạch. Trước khi hoàn tất EPIC 4, deposit/withdraw là luồng demo và chưa được xem là đạt security Definition of Done toàn hệ thống.

## 5. Bằng chứng kiểm thử

| Cổng kiểm tra | Kết quả |
|---|---|
| Worker unit tests | 12/12 pass |
| ESLint | pass |
| `npm audit --omit=dev` | 0 vulnerabilities |
| Firestore Rules emulator | 7/7 pass; Firebase CLI trả exit 1 riêng lúc shutdown emulator trên Windows sau khi script đã exit code 0 |
| Worker integration emulator | 1/1 pass |
| Android unit/lint/debug build | pass |
| Android instrumentation trên `Resizable_Experimental`, Android 17/API 37 | 6/6 pass |
| Staging APK | build pass |
| Release APK + lint vital | build pass |

Integration scenario bao phủ:

- Officer tạo policy 600 bps và replay cùng idempotency key.
- Customer nhận đủ Checking/Saving/Mortgage cùng trường riêng của từng loại.
- Nạp 5.000.000 VND, replay không nạp lần hai.
- Rút 2.000.000 VND và thấy balance/history cập nhật.
- Rút vượt số dư bị từ chối.
- Hai lệnh rút 8.000.000 VND đồng thời trên số dư 15.000.000 VND: chỉ đúng một lệnh thành công.
- Mỗi transaction có đúng hai ledger entry và tổng có dấu bằng 0.
- History filter `WITHDRAW` + `COMPLETED` trả đúng dữ liệu.
- Ngày không tồn tại như `2026-02-31` bị từ chối.
- Guest không thể mở trực tiếp account detail hoặc savings policy screen.

## 6. Triển khai cloud ngày 28/11/2026

| Environment | Worker | Version |
|---|---|---|
| Development | `tnbank-api-dev` | `f0f0ac9f-967b-46f9-99cf-367c7ea4e1c7` |
| Staging | `tnbank-api-staging` | `df8e12e8-3c54-4a2a-9833-4b3752c3c936` |
| Production | `tnbank-api-production` | `8821b131-742f-4040-a5f4-009ce5106bae` |

Health endpoint phản hồi đủ ba môi trường; gọi `/v1/accounts` không có token trả `401` đủ 3/3. Truy cập ẩn danh collection `transactions` qua Firestore REST bị từ chối `403` đủ 3/3 sau khi release Rules.

Firestore Rules và Indexes đã deploy thành công ngày 28/11/2026 lên `tnbank-c223d`, `tnbank-staging` và `tnbank-production`. CLI xác minh cả ba project đều có:

- Index `bankAccounts`: `ownerId ASC`, `type ASC`, `__name__ ASC`.
- Index `transactions`: `ownerId ASC`, `createdAt DESC`, `__name__ DESC`.
- Rules mới biên dịch và được release thành công trên cả ba project.

## 7. Việc còn chờ trước khi đánh dấu EPIC 3 hoàn tất tuyệt đối

- Chạy authenticated cloud smoke bằng Customer/Officer test account và chụp evidence đã che dữ liệu nhạy cảm.
- Kiểm tra thủ công ba layout, filter/phân trang, empty/error/retry trên emulator và ít nhất một thiết bị thật.
- Nối OTP proof; giao dịch giá trị cao nối thêm face proof trong EPIC 4.
- Tạo dữ liệu mortgage có scheduled payment/next due date thực tế nếu account cũ đang mang giá trị mặc định.

Không đánh dấu `[x]` cho các mục phụ thuộc các việc trên; `plan.md` dùng `[-]` để phản ánh đúng trạng thái code/test đạt nhưng cloud/manual/security evidence chưa đủ.
