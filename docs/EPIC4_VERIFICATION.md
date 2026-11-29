# EPIC 4 — Transaction management verification

Ngày xác minh: 28/11/2026.

## Phạm vi đã triển khai

- Android Java/XML: màn hình chuyển tiền nội bộ/liên ngân hàng, chọn tài khoản nguồn, chọn người thụ hưởng đã lưu, resolve tên, xác nhận che số tài khoản, OTP và biên lai.
- Worker: prepare/lookup/commit transfer, beneficiary, face proof cho giao dịch giá trị cao, tra cứu trạng thái và payment sandbox callback.
- Firestore: cập nhật số dư và double-entry ledger trong cùng transaction; client bị chặn truy cập trực tiếp các collection nhạy cảm.
- Hạn mức backend: `50.000.000 VND/lần`, `100.000.000 VND/ngày`; face proof từ `10.000.000 VND`.
- Payment sandbox: HMAC-SHA256 trên `timestamp.rawBody`, cửa sổ 5 phút, event idempotency, các trạng thái `PENDING/COMPLETED/FAILED/REVERSED`.

## Bằng chứng tự động

- `npm test`: 16/16 unit tests đạt.
- `npm run lint`: đạt, không có ESLint error.
- Firebase Emulator integration: đạt 1/1 kịch bản end-to-end.
- Integration đã kiểm tra OTP sai không tạo transaction, OTP đúng, retry trả cùng transaction ID, hai commit đồng thời chỉ trừ tiền một lần, hai ledger entries cân bằng, transfer giá trị cao bị từ chối khi thiếu face proof, signed callback giả trả 401 và callback lặp không xử lý lại.
- `:app:compileDebugJavaWithJavac`: build thành công.

## Triển khai

- Worker Dev/Staging/Production đã deploy.
- `PAYMENT_WEBHOOK_SECRET` là encrypted Worker secret riêng ở từng environment, không lưu trong Git.
- Firestore Rules đã compile và deploy thành công lên `tnbank-c223d`, `tnbank-staging`, `tnbank-production`.
- Cloud health smoke đạt 3/3; callback dùng chữ ký giả trả `401` trên cả 3 environment.

## Kiểm thử thủ công còn cần ghi hình

- Chạy luồng Android trên emulator/device với customer đã có Checking balance và eKYC APPROVED.
- Ghi bằng chứng UI cho nội bộ, liên ngân hàng, chọn beneficiary, OTP và receipt.
- Ghi bằng chứng giao dịch giá trị cao với ảnh face proof trên thiết bị thật; backend và integration đã đạt nhưng camera/biometric cần kiểm tra theo phần cứng.
- Production để `OTP_DEMO_MODE=false`; phải cấu hình nhà cung cấp OTP thật trước smoke test có OTP.
