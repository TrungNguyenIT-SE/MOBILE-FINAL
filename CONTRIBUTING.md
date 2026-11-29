# Hướng dẫn đóng góp

## Nhánh

- `main`: luôn build được, chỉ merge qua pull request.
- `feature/<issue-id>-<short-name>`: tính năng.
- `fix/<issue-id>-<short-name>`: sửa lỗi.
- `docs/<short-name>`: tài liệu.

## Quy trình

1. Chọn issue có acceptance criteria.
2. Tạo nhánh từ `main`.
3. Thay đổi trong phạm vi nhỏ, thêm test phù hợp.
4. Chạy `gradlew.bat testDebugUnitTest lintDebug assembleDebug`.
5. Mở PR, đính kèm screenshot/video nếu đổi UI.
6. Cần ít nhất một reviewer; người viết không tự merge khi chưa review.

## Quy tắc an toàn

- Không commit API key, credential, OTP, token, PII, eKYC image hay production data.
- Không log password, token, số tài khoản đầy đủ hoặc dữ liệu tài chính.
- Thay đổi balance, ledger, OTP và role phải được review chéo.
