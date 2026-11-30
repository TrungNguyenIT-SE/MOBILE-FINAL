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
6. Dán nguyên HTML sau vào **Message**. Phải giữ nguyên cả hai placeholder `%LINK%` trong thẻ liên kết và placeholder `%EMAIL%`:

```html
<p>Xin chào,</p>
<p>TNBANK nhận được yêu cầu đặt lại mật khẩu cho tài khoản <strong>%EMAIL%</strong>.</p>
<p>Vui lòng nhấn vào liên kết bên dưới để tạo mật khẩu mới:</p>
<p><a href='%LINK%'>Đặt lại mật khẩu TNBANK</a></p>
<p>Liên kết này chỉ nên được mở bởi chính bạn. Nếu không thực hiện yêu cầu, bạn có thể bỏ qua email này.</p>
<p>Trân trọng,</p>
<p><strong>TNBANK</strong><br>An tâm trong từng giao dịch</p>
```

7. Giữ nguyên **Action URL** mặc định `...firebaseapp.com/__/auth/action` cho bản demo; không chọn **Customize action URL** khi chưa có web action handler riêng.
8. Kiểm tra preview, lưu template và gửi thử bằng tài khoản dev.
9. Không đưa OTP, mật khẩu, API key hoặc thông tin nhạy cảm vào template.

## Giới hạn và hướng production

Email template do Firebase gửi có mức tùy biến giới hạn. Sender domain và action-link domain mang thương hiệu cần domain đã xác minh trong Firebase. Nếu cần HTML hoàn toàn tùy biến, backend phải sinh password-reset action link qua Firebase Admin SDK rồi gửi bằng nhà cung cấp email riêng; không được đưa Admin credential vào Android app.

Tài liệu chính thức:

- <https://firebase.google.com/docs/auth/android/manage-users>
- <https://firebase.google.com/docs/auth/email-custom-domain>
- <https://firebase.google.com/docs/auth/admin/email-action-links>
