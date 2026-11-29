# EPIC 8 — UI/UX và accessibility

Ngày xác minh: 29/11/2026  
Phạm vi: Android Java/XML của TNBANK, không thay đổi contract nghiệp vụ hoặc quyền của EPIC 1–7.

## 1. Design system đã áp dụng

### Màu và tương phản

| Token | Light | Dark | Mục đích |
|---|---|---|---|
| `colorPrimary` | `#006A62` | `#73D8CD` | CTA, trạng thái chọn |
| `colorSurface` | `#F7F9FC` | `#101820` | nền màn hình |
| `colorOnSurface` | `#122033` | `#E5EDF5` | nội dung chính |
| Supporting text | `#536479` | `#BAC8D6` | nội dung phụ |
| Error | `#BA1A1A` | `#FFB4AB` | lỗi, luôn đi kèm tiền tố “Lỗi” |
| Warning container | `#FFE08A` | `#5B4300` | banner offline có biểu tượng và chữ |

Tỷ lệ WCAG đã tính: trắng/primary `6.49:1`, text/surface `15.55:1`, supporting/surface `5.74:1`, error/surface `6.13:1`; dark text/surface `15.14:1`, dark supporting/surface `10.50:1`. Các cặp chữ thường đều đạt tối thiểu `4.5:1`.

### Type, spacing, shape và component

- Type scale dùng Material 3: `HeadlineMedium` cho tiêu đề màn hình, `TitleMedium` cho section, `BodyMedium` cho nội dung/supporting/error.
- Spacing scale: `4/8/12/16/24/32dp`; screen padding `20dp`, tăng lên `32dp` từ `sw600dp`.
- Radius: `8/12/16dp`; button/form/dialog/card dùng shape token thay vì đặt rời rạc.
- Touch target tối thiểu `48dp`; primary/outlined button và spinner dùng cùng chuẩn.
- Form dùng outlined input, hint/label, input type, IME action và thông báo lỗi tại trường khi có thể.
- Light/dark palette được khai báo riêng; không dùng navy tối làm heading trên dark surface.

Nguồn triển khai: `res/values/{colors,dimens,styles,themes}.xml`, `res/values-night`, `res/values-sw600dp`.

## 2. Information architecture và wireframe

### Guest/Auth

```text
[Splash: logo + trạng thái tải]
             |
             v
[Đăng nhập]
  Logo / tiêu đề / mô tả
  Email
  Mật khẩu + hiện/ẩn
  [Tiếp tục]
  [Quên mật khẩu]
  Error/offline state
             |
       role + status
        /          \
 Customer          Officer
```

Back ở màn hình gốc không đưa người dùng về phiên đã đăng xuất. Dialog khôi phục có nút hủy và gửi email.

### Customer dashboard

```text
[Tổng quan khách hàng]
  Tên + mã khách hàng + eKYC
  [Hồ sơ] [eKYC/sinh trắc/2FA]
  [Chuyển tiền] [Tiện ích]
  [Chi nhánh] [Trợ lý]

  Tài khoản
  [Hiện số dư và số tài khoản]
  +--------------------------------+
  | CHECKING / ACTIVE              |
  | •••• 1234 / •••••• VND        | -> Chi tiết
  +--------------------------------+
  Empty / loading / retry
  [Đăng xuất]
```

Thông tin tài chính được ẩn mặc định. Nút hiện/ẩn có nhãn thay đổi theo trạng thái và nội dung đọc màn hình đầy đủ.

### Account detail

```text
[Chi tiết tài khoản]
  Loại / trạng thái
  •••• 1234 / •••••• VND
  [Hiện thông tin]

  CHECKING: [Số tiền] [Nạp] [Rút]
  SAVING: lãi suất + lợi nhuận tháng
  MORTGAGE: dư nợ + kỳ trả + ngày đến hạn

  [Bộ lọc loại/trạng thái/từ–đến ngày]
  [Áp dụng]
  Lịch sử / empty / loading / next page
  [Quay lại]
```

### Transfer

```text
[Chuyển tiền]
  Tài khoản nguồn (label + selector)
  Loại chuyển tiền (label + selector)
  Người thụ hưởng đã lưu
  Ngân hàng / tài khoản nhận
  [Kiểm tra tên người nhận]
  Số tiền / nội dung / lưu người nhận
          |
          v
  Confirmation summary
  [Xác nhận và tạo OTP]
          |
  OTP + face proof khi high-value
  [Chuyển tiền an toàn]
          |
  Receipt có trạng thái bằng chữ
```

### Utilities

```text
[Tiện ích và mua sắm]
  Tài khoản thanh toán
  Nhóm: Bill / Top-up / Flight / Movie / Hotel / E-commerce
  Dịch vụ + mã tham chiếu
  [Tra cứu] -> Quote
  Confirmation -> OTP -> Commit
  Receipt
  Lịch sử / empty state
```

### Security/eKYC

```text
[eKYC, sinh trắc và 2FA]
  Consent rõ mục đích
  [ ] Tôi đồng ý
  Preview ảnh + [Chụp/Chụp lại]
  [Gửi hồ sơ eKYC] -> status/rejection reason
  [Kiểm tra sinh trắc thiết bị]
  OTP sandbox -> create -> verify
```

### Branch navigation

```text
[Chi nhánh và tuyến đi bộ]
  Location status / permission rationale / fallback
  Map: vị trí user + nhiều branch
  [Tìm tuyến đi bộ ngắn nhất]
  Branch + km + phút
  Error + retry / mở cài đặt vị trí
```

### AI chatbot

```text
[Trợ lý TNBANK]
  Privacy warning
  Empty conversation
  Assistant bubble        User bubble
  Deep-link action button
  Loading / error / retry
  [Nhập câu hỏi................]
  [Gửi tin nhắn]
```

Tin nhắn mới của assistant được announce; danh sách tự cuộn xuống cuối; nút gửi bị khóa khi input rỗng/đang gửi.

### Officer dashboard

```text
[Quản lý khách hàng]
  [Duyệt eKYC] [Chính sách Savings]

  Tạo customer + 3 account
  Email / temporary password / profile fields
  [Tạo khách hàng] + loading/result
  -------------------------------
  Tìm theo CUS/email
  [Tìm kiếm] + loading/empty/error
  Customer summary + account numbers masked
  Edit profile
  [Cập nhật] [Kích hoạt] [Khóa] [Vô hiệu hóa]
  [Đăng xuất]
```

Luồng con officer: dashboard → eKYC queue → approve/reject/resubmission → back; dashboard → savings policy → validate/create → back.

## 3. Accessibility behavior

- Tiêu đề màn hình có `accessibilityHeading`.
- Logo/ảnh eKYC/loading có mô tả phù hợp; thành phần văn bản không bị gắn content description trùng lặp.
- Error/status quan trọng dùng live region; receipt/chat mới được announce.
- Màu không phải tín hiệu duy nhất: error có tiền tố “Lỗi”, success có “Thành công”, offline có biểu tượng cảnh báo và câu chữ, trạng thái nghiệp vụ luôn hiển thị bằng text.
- Label hiển thị và `labelFor` được dùng cho các selector chuyển tiền/tiện ích.
- OTP dùng `numberPassword`; trường không phù hợp autofill được loại khỏi autofill; login cung cấp username/password autofill hints.
- Native/system back và nút Quay lại đều pop đúng một destination; logout dùng root navigation; predictive back được bật.
- Portrait không bị khóa; màn hình cuộn khi chiều cao nhỏ hoặc font lớn; `adjustResize` tránh bàn phím che form.
- Banner offline toàn cục quan sát network state và announce khi mất/có lại kết nối.

## 4. State matrix

| State | Biểu diễn |
|---|---|
| Loading | progress indicator có mô tả “Đang tải dữ liệu…” và khóa CTA gây duplicate |
| Empty | câu mô tả rõ “Chưa có…”/“Không có…”, không chỉ để vùng trống |
| Error | vùng lỗi có chữ, live region, retry nếu retryable |
| Offline | banner toàn ứng dụng + các validation chặn request cần mạng |
| Success | receipt/Snackbar/status bằng chữ; không chỉ đổi màu |
| Sensitive | số tài khoản chỉ lộ 4 ký tự cuối, balance ẩn mặc định ở customer; officer cũng thấy account mask |

## 5. Bằng chứng tự động

- `assembleDebug`: đạt.
- `testDebugUnitTest`: đạt, gồm test mask số tài khoản null/rỗng/ngắn/dài.
- `lintDebug`: đạt; sau sửa cuối không còn lỗi accessibility `ContentDescription`.
- `connectedDebugAndroidTest`: 6/6 đạt trên `Resizable_Experimental` API 36/Android 17; gồm guest routing và chặn mở trực tiếp màn hình sai role.
- AVD hierarchy ở `docs/evidence/epic8/`:
  - `phone-360x800.xml`, font `1.0`: màn hình login vừa viewport.
  - `phone-320x568-font130.xml`, font `1.3`: root chuyển sang scrollable, CTA/form vẫn có trong hierarchy.
  - `tablet-600x960.xml`, font `1.0`: dùng responsive resources `sw600dp`.

## 6. Checklist manual trước release

- [ ] Chạy Accessibility Scanner trên login, hai dashboard và bốn luồng customer chính.
- [ ] Duyệt toàn bộ bằng TalkBack: thứ tự focus, label, announce error/receipt/chat.
- [ ] Kiểm tra font `1.0/1.3/1.5/2.0`, light/dark và portrait/landscape trên thiết bị thật.
- [ ] Chụp screenshot customer/officer với dữ liệu seed nhưng không lộ dữ liệu thật.
- [ ] Kiểm tra keyboard navigation/switch access và toàn bộ touch target bằng Layout Inspector.

Các mục manual là evidence release/thiết bị, không phải phần code còn thiếu của EPIC 8.
