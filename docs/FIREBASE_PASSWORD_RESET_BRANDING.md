# TNBANK password reset branding

## Phạm vi đã tự động hóa trong app

- Dialog khôi phục dùng logo, typography, TextInput và privacy copy của TNBANK.
- Email được validate ngay trong dialog; dialog không tự đóng khi dữ liệu sai.
- `FirebaseAuth.setLanguageCode("vi")` được đặt trước `sendPasswordResetEmail`, vì vậy phần giao diện do Firebase hỗ trợ sẽ ưu tiên tiếng Việt.
- Phản hồi sau khi gửi không xác nhận email có tồn tại, tránh lộ danh sách tài khoản.

## Cấu hình một lần trên Firebase Console

Thực hiện riêng cho Dev, Staging và Production:

1. Mở Firebase Console và chọn project tương ứng.
2. Vào **Authentication → Templates**.
3. Mở template **Password reset** bằng nút chỉnh sửa.
4. Đặt sender name thành `TNBANK`.
5. Đặt subject thành `Đặt lại mật khẩu TNBANK`.
6. Có thể dùng nội dung sau, nhưng phải giữ placeholder liên kết mà Firebase cung cấp:

```text
Xin chào,

TNBANK nhận được yêu cầu đặt lại mật khẩu cho tài khoản %EMAIL%.

Vui lòng sử dụng liên kết bên dưới để tạo mật khẩu mới:
%LINK%

Liên kết chỉ nên được mở bởi chính bạn. Nếu không thực hiện yêu cầu này, bạn có thể bỏ qua email.

TNBANK — An tâm trong từng giao dịch
```

7. Kiểm tra preview, lưu template và gửi thử bằng tài khoản dev.
8. Không đưa OTP, mật khẩu, API key hoặc thông tin nhạy cảm vào template.

## Giới hạn và hướng production

Email template do Firebase gửi có mức tùy biến giới hạn. Sender domain và action-link domain mang thương hiệu cần domain đã xác minh trong Firebase. Nếu cần HTML hoàn toàn tùy biến, backend phải sinh password-reset action link qua Firebase Admin SDK rồi gửi bằng nhà cung cấp email riêng; không được đưa Admin credential vào Android app.

Tài liệu chính thức:

- <https://firebase.google.com/docs/auth/android/manage-users>
- <https://firebase.google.com/docs/auth/email-custom-domain>
- <https://firebase.google.com/docs/auth/admin/email-action-links>
