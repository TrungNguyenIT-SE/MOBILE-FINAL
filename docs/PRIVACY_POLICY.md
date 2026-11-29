# TNBANK Demo — Privacy notice

Ngày cập nhật: 28/11/2026.

Ứng dụng đồ án TNBANK xử lý thông tin đăng nhập, hồ sơ khách hàng, dữ liệu tài chính demo, ảnh eKYC, vị trí khi người dùng mở bản đồ và nội dung người dùng chủ động gửi vào chatbot.

## Chatbot AI

- Nội dung chatbot sau khi lọc có thể được xử lý bởi Groq hoặc Cloudflare Workers AI.
- Không nhập OTP, mật khẩu, credential, API key, số tài khoản đầy đủ hoặc ảnh/thông tin eKYC vào chatbot.
- Backend tự động redact email, chuỗi giống số tài khoản, OTP và credential trước khi gọi AI.
- Chatbot chỉ giải thích và điều hướng; không được tạo, xác nhận, duyệt hoặc bỏ qua OTP/confirmation cho giao dịch.
- Truy vấn giao dịch tháng chỉ tạo số liệu tổng hợp thuộc user đang đăng nhập; không gửi raw transaction hoặc dữ liệu user khác cho AI.
- Metric chỉ gồm provider, latency, status, token usage và fallback reason; không lưu API key hoặc prompt tài chính thô trong metric.

## Vị trí

Vị trí chỉ được yêu cầu khi người dùng mở màn hình chi nhánh, dùng để tính tuyến đi bộ và không được thu thập nền. Khi từ chối, ứng dụng dùng vị trí demo trung tâm TP.HCM.

## eKYC

Ảnh eKYC/face proof được giữ trong Workers KV riêng tư, không có public URL và chỉ truy cập qua backend có authorization.

Đây là ứng dụng phục vụ đồ án và dữ liệu tài chính là dữ liệu demo; không sử dụng cho giao dịch ngân hàng thật.
