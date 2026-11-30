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

## Khi Firebase khóa cập nhật template cho project

Nếu Console hiển:

> Email template updates are currently unavailable for this project.

thì đây là hạn chế phía Firebase đối với project, không phải lỗi HTML hay placeholder. Không tự nâng Spark lên Blaze chỉ để thử sửa lỗi này.

1. Giữ template mặc định; luồng reset password vẫn hoạt động.
2. Template mặc định dùng `%APP_NAME%`, giá trị này lấy từ display name của Google Cloud/Firebase project. Trên giao diện Console mới có thể không còn nhóm **Public settings**. Kiểm tra tên project ở thanh trên cùng hoặc **Project settings → General → Project name**; nếu đã là `TNBANK` thì không cần chỉnh thêm. Một số giao diện cũ chỉ hiển trường public-facing name khi mở cấu hình Google provider trong **Authentication → Sign-in method**.
3. Mở liên kết **Firebase Support** ngay trong banner, chọn Authentication/email templates và gửi project ID, thông báo lỗi cùng screenshot.
4. App vẫn giữ branded reset dialog và `setLanguageCode("vi")`; chỉ phần template phía máy chủ tạm thời dùng mặc định.
5. Chỉ chuyển sang Admin-generated action link + email provider riêng nếu yêu cầu production bắt buộc email HTML mang thương hiệu.

Tài liệu chính thức:

- <https://firebase.google.com/docs/auth/android/manage-users>
- <https://firebase.google.com/docs/auth/email-custom-domain>
- <https://firebase.google.com/docs/auth/admin/email-action-links>
