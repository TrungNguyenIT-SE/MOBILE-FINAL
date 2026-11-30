# TNBANK UI/UX Big Update — Kế hoạch và prompt tạo ảnh

Ngày lập: 30/11/2026  
Trạng thái: premium vertical slice + visual remediation v2 đã triển khai; manual hardening/evidence còn tiếp tục
Phạm vi: Android Java/XML, Material Components, Customer và Officer  

## 0. Trạng thái bộ nhận diện đã tạo

Ngày tạo: 30/11/2026

Công cụ: image generation tích hợp, sau đó tối ưu WebP bằng `cwebp`

- Đã tạo đủ 10 nhóm asset trong manifest: logo master, launcher foreground, Login background, Home hero, ba banner, hai empty state và AI assistant avatar; empty-transaction và AI avatar có thêm bản sửa v3 sau visual QA.
- PNG master được lưu tại [`design/brand/generated`](../design/brand/generated/README.md); bản WebP production đã được đặt trong `app/src/main/res/drawable-nodpi` với hậu tố `_v2`.
- Các asset chính đã được kích hoạt trong launcher, Splash, Login, Home, Account, Utilities và Chat. Empty-state/assistant variant vẫn cần duyệt trên light/dark surface và launcher mask cần kiểm tra thủ công.
- Prompt thực thi giữ nguyên nội dung các mục 8-11, được chuẩn hóa thêm theo schema `logo-brand`, `stylized-concept` hoặc `ads-marketing`; tất cả đều dùng logo master v2 làm identity reference cho các ảnh tiếp theo.
- Trạng thái hiện tại là **generated + optimized + integrated, pending full authenticated/device approval**.
- Remediation v2 đã tách logo khỏi nền tối bằng white/gold plate, đồng bộ native/in-app Splash, thêm icon quick action, nâng Profile/Transfer/Map và bổ sung map offline degradation.

## 1. Kết quả cần đạt

Đợt cập nhật này biến UI hiện tại từ một bản chức năng thành sản phẩm demo ngân hàng số có chất lượng trình bày cao. Mục tiêu không phải sao chép một ngân hàng cụ thể mà là áp dụng những pattern tốt: hierarchy rõ, thao tác tài chính nhanh, cá nhân hóa có kiểm soát, cảm giác an toàn và đầy đủ trạng thái.

Ba màn hình phải tạo khác biệt ngay trong lần demo đầu tiên:

1. **Login:** thương hiệu rõ, đáng tin, không làm chậm đăng nhập.
2. **Customer Home:** thấy ngay tổng quan tài chính và tác vụ thường dùng.
3. **Transfer:** tiến trình ngắn, minh bạch, confirmation/OTP an toàn và receipt đẹp.

Sau ba màn hình này mới mở rộng cùng ngôn ngữ thiết kế sang Account, Utilities, eKYC, Map, Chat và Officer.

## 2. Cơ sở tham chiếu sản phẩm

Các tham chiếu chỉ được dùng để học pattern, không sao chép nhận diện:

- [MBBank App](https://www.mbbank.com.vn/ca-nhan/priority/thanh-toan/thanh-toan-trong-nuoc/app-mbbank/app-mbbank): tập trung các nhu cầu tài chính và thanh toán thường ngày, thao tác đơn giản.
- [Hướng dẫn sử dụng App MBBank](https://www.mbbank.com.vn/tin-tuc/blog/cach-su-dung-app-mbbank): Home dẫn đến tài khoản/số dư, chuyển tiền, hóa đơn, nạp tiền, tiết kiệm, thẻ và lịch sử.
- [Techcombank Mobile](https://techcombank.com/khach-hang-ca-nhan/ngan-hang-truc-tuyen/ngan-hang-so/techcombank-mobile): gom thanh toán hóa đơn, QR và các tác vụ số trong một trải nghiệm.
- [Giao diện Techcombank mới](https://techcombank.com/thong-tin/thong-bao/techcombank-ra-mat-giao-dien-hoan-toan-moi-nang-tam-trai-nghiem-tai-chinh-so): nhấn mạnh cá nhân hóa nhưng vẫn giữ luồng tài chính rõ.
- [Android edge-to-edge cho Views](https://developer.android.com/develop/ui/views/layout/edge-to-edge), [responsive/adaptive Views](https://developer.android.com/develop/ui/views/layout/responsive-adaptive-design-with-views) và [accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles): chuẩn kỹ thuật bắt buộc khi triển khai.

## 3. Art direction của TNBANK

### 3.1. Tính cách thương hiệu

- Tin cậy, bình tĩnh, chính xác.
- Hiện đại và có chiều sâu, không neon/cyberpunk.
- Cao cấp vừa đủ, không lạm dụng vàng, gradient hoặc kính mờ.
- Thân thiện với người Việt nhưng không dùng motif văn hóa một cách sáo rỗng.
- Nguyên bản, không giống logo hoặc màn hình của VietinBank, MB, Techcombank, VPBank, BIDV hay ngân hàng khác.

### 3.2. Hệ màu đề xuất

| Vai trò | Màu đề xuất | Cách dùng |
|---|---|---|
| Deep Navy | `#071C33` | header, hero, nền premium, dark surface |
| Emerald | `#007D72` | primary action, selected state, link quan trọng |
| Mint | `#A7E8DA` | highlight nhẹ, chart, illustration |
| Warm Gold | `#D6A84B` | điểm nhấn premium, tối đa khoảng 5-10% diện tích |
| Cloud | `#F5F7FA` | light background |
| Ink | `#122033` | primary text |

Màu trong bảng là hướng art direction. Khi code phải ánh xạ thành semantic token và kiểm tra contrast cho từng cặp chữ/nền; không thay trực tiếp các token EPIC 8 mà chưa chạy contrast test.

### 3.3. Ngôn ngữ hình ảnh

- Gradient navy -> emerald mềm, vùng sáng rộng và ít điểm nhiễu.
- Hình học trừu tượng gợi chuyển động tài chính, kết nối và bảo mật.
- Card radius 20-24dp cho hero; 16-20dp cho card nội dung; 12-16dp cho input.
- Elevation nhẹ hoặc tonal surface; tránh shadow đen nặng.
- Icon vector outline/rounded thống nhất 24dp.
- Ảnh AI không chứa text, số tiền, QR, logo hoặc CTA; Android sẽ vẽ toàn bộ nội dung động.

## 4. Information architecture mục tiêu

### Customer Home

```text
[Edge-to-edge branded header]
  Avatar  Xin chào, {firstName}        Thông báo
  [Tổng số dư  •••••••• VND] [Hiện/ẩn]
  [Chuyển tiền] [Quét QR] [Hóa đơn] [Nạp tiền]

  Tài khoản của tôi                         Xem tất cả
  [horizontal account cards: checking/saving/mortgage]

  Chi tiêu tháng này / cash-flow insight
  [chart nhỏ + con số, không phán đoán tài chính]

  [banner artwork + Android title/subtitle/CTA]

  Giao dịch gần đây                         Xem tất cả
  [transaction rows]

[Tổng quan | Tài khoản | Thanh toán | Trợ lý | Cá nhân]
```

### Transfer

```text
Bước 1: Chọn người nhận/ngân hàng
        -> recent beneficiary + scan/paste account
Bước 2: Nhập tiền/nội dung
        -> money input + available balance + fee
Bước 3: Xác nhận
        -> source/destination/amount/fee/time; mask đúng
Bước 4: OTP hoặc high-value verification
        -> không được deep-link bỏ qua
Bước 5: Receipt
        -> status + reference + dd/MM/yyyy HH:mm + share an toàn
```

### Officer Home

```text
[Officer identity + role + logout/security]
[KPI cards: chờ KYC | customer active | task cần xử lý]
[Tìm customer]
[Quick actions: tạo customer | mở account | quản lý rate]
[Action queue có status chip và thời gian]
[Audit shortcut]
```

## 5. Component kit bắt buộc

| Component | Nội dung/state tối thiểu |
|---|---|
| `TnTopAppBar` | title, back/avatar, notification/action, insets |
| `BalanceHeroCard` | masked/revealed, loading, error, account switch |
| `QuickActionItem` | icon vector, label tối đa 2 dòng, enabled/disabled |
| `AccountCard` | type, nickname, masked number, balance/metric, status |
| `TransactionRow` | icon/category, merchant/note, date, signed amount, status |
| `PromoBannerCard` | artwork, Android title/subtitle/CTA, dismiss/indicator nếu carousel |
| `StatusChip` | icon + text; không chỉ dùng màu |
| `TnAmountInput` | currency format, raw value, error, available balance |
| `TnEmptyState` | illustration optional, title, description, action |
| `TnSkeleton` | cùng kích thước content thật, không flash liên tục |
| `TnBottomNav` | 5 destination, selected state, content description |
| `ReceiptCard` | result, reference, timestamp, details, safe share |

Mỗi component phải có light/dark, loading/empty/error/disabled, font scale và TalkBack behavior trước khi được xem là hoàn thành.

## 6. Asset manifest

| File đề xuất | Tỉ lệ/kích thước nguồn | Đầu ra | Mục đích |
|---|---:|---|---|
| `tnbank_logo_master` | 2048x2048 | SVG + PNG transparent | nguồn logo master |
| `ic_launcher_foreground` | 1024x1024 | PNG transparent | adaptive icon foreground |
| `bg_login` | 1440x2560, 9:16 | WebP | login background, giữ vùng form dễ đọc |
| `bg_home_hero` | 1600x900, 16:9 | WebP | header/hero, crop linh hoạt |
| `banner_savings` | 1600x720, 20:9 | WebP | banner tiết kiệm |
| `banner_secure_transfer` | 1600x720, 20:9 | WebP | banner chuyển tiền an toàn |
| `banner_utilities` | 1600x720, 20:9 | WebP | banner tiện ích/thanh toán |
| `empty_transactions` | 1024x1024 | WebP/PNG transparent | empty transaction history |
| `empty_search` | 1024x1024 | WebP/PNG transparent | không có kết quả |
| `ai_assistant_avatar` | 1024x1024 | PNG transparent | avatar chatbot |

Quy tắc asset:

- Giữ file master ngoài `res`; đưa bản đã tối ưu vào đúng `drawable-nodpi` hoặc density bucket.
- Logo/icon ưu tiên vector có path sạch. Nếu GPT chỉ trả PNG, cần vector hóa và kiểm tra thủ công trước khi dùng ở kích thước nhỏ.
- Không commit file nguồn quá lớn không cần thiết; WebP production nên giữ chất lượng tốt nhưng có budget.
- Với background/banner, giữ vùng trống đã chỉ định để text Android không đè vào chủ thể.
- Lưu prompt, ngày tạo, công cụ, license/terms và người duyệt trong asset source log.

## 7. Cách dùng bộ prompt

1. Tạo **một asset mỗi lần**, không yêu cầu GPT dựng cả bộ trong một ảnh.
2. Đính kèm logo đã duyệt khi tạo các asset sau để màu và hình học nhất quán.
3. Chọn đúng tỉ lệ trong công cụ; yêu cầu độ phân giải lớn hơn kích thước hiển thị.
4. Không yêu cầu AI viết tiếng Việt trong ảnh. Title, subtitle, amount và CTA phải là Android text.
5. Sau mỗi ảnh, yêu cầu một vòng sửa: bố cục, safe space, tương phản và loại bỏ chi tiết giống thương hiệu khác.
6. Tải file gốc, không chụp màn hình kết quả.

### Khối art direction dùng chung

Dán đoạn này vào đầu mỗi prompt banner/background/illustration:

```text
Create an original visual identity asset for TNBANK, a fictional Vietnamese digital bank. Premium, calm, trustworthy and contemporary fintech art direction. Use deep navy #071C33, emerald #007D72, soft mint #A7E8DA and restrained warm-gold #D6A84B accents. Sophisticated geometric forms, clean composition, subtle depth, gentle lighting and restrained gradients. The design must be original and must not imitate or contain the logos, symbols, layouts or brand trade dress of VietinBank, MB Bank, Techcombank, VPBank, BIDV or any real bank.
```

## 8. Prompt tạo logo và app icon

### 8.1. Logo symbol master

```text
Design a completely original symbol for TNBANK, a fictional Vietnamese digital bank. Build one memorable geometric mark by combining an abstract letter T, a subtle letter N, a secure arch and a forward path. The result should communicate trust, financial progress and digital simplicity without using a bank building, shield cliché, currency symbol, coin, credit card or national emblem. Minimal vector geometry, balanced negative space, distinctive silhouette, professional proportions, flat colors using deep navy #071C33 and emerald #007D72 with an optional tiny warm-gold #D6A84B accent. It must remain recognizable at 24 px and work in one color. Centered isolated mark, transparent background, no mockup, no 3D, no gradients, no shadows, no watermark, no other logo and no text. Output a square 2048x2048 transparent PNG and, if supported, a clean editable SVG.
```

Sau khi chọn symbol, tự dàn wordmark `TNBANK` bằng font có license phù hợp trong công cụ vector; không phụ thuộc chữ do model ảnh sinh.

### 8.2. Adaptive launcher icon

```text
Using the attached approved TNBANK symbol, create an Android adaptive launcher icon foreground. Preserve the exact logo geometry. Use a crisp emerald-and-mint mark with a very small warm-gold accent, centered inside the Android adaptive icon safe zone, generous padding, strong legibility at 48 px, transparent canvas. No background tile, no text, no glow, no drop shadow, no mockup, no rounded-square frame, no watermark. Output 1024x1024 transparent PNG.
```

## 9. Prompt tạo background

### 9.1. Login background

```text
Create a portrait mobile banking login background, 1440x2560, 9:16. Premium deep-navy to emerald atmosphere with subtle flowing geometric ribbons that suggest secure digital connections and financial momentum. Keep the central and lower 55% calm, dark and low-detail so Android login fields and buttons remain highly readable. Place the decorative focus near the upper-right edge, respect generous safe margins and allow edge-to-edge cropping. No people, no phone mockup, no UI controls, no text, no numbers, no currency symbols, no QR code, no logo, no watermark, no real-bank resemblance. Production-ready polished background, restrained contrast, no visual noise.
```

### 9.2. Customer Home hero background

```text
Create a premium mobile banking dashboard hero background, 1600x900, 16:9. Deep navy base with an elegant emerald light field, subtle mint contour lines and a restrained warm-gold highlight. Abstract forms should imply connection, protection and forward movement. Keep the left 60% and center visually quiet for an Android greeting, masked balance and action buttons; concentrate decorative detail toward the right and outer edges. No embedded text, no amount, no card number, no UI, no logo, no person, no city landmark, no watermark. Must crop safely to wide and tall phone headers and remain readable in dark mode.
```

## 10. Prompt tạo banner

### 10.1. Banner tiết kiệm

```text
Create a 1600x720, 20:9 promotional illustration for a Vietnamese digital bank savings feature. Show an original abstract growth concept: layered emerald steps and a refined upward light path leading to a small warm-gold horizon, sophisticated and credible rather than playful. Reserve the left 48% as clean low-detail navy space for Android title, subtitle and CTA; place the illustration on the right. No text, no percentage, no money amount, no coin pile, no piggy bank, no logo, no UI button, no watermark and no real-bank branding. Clean premium fintech style, safe crop margins, subtle depth.
```

### 10.2. Banner chuyển tiền an toàn

```text
Create a 1600x720, 20:9 premium illustration for secure instant bank transfers. Visualize two elegant abstract nodes connected by a protected luminous path, with a subtle verification pulse and layered geometry suggesting encryption. Use deep navy, emerald, mint and a minimal warm-gold accent. Reserve the left 48% as clean dark safe space for Android text and CTA; keep the concept on the right. No shield cliché, no padlock icon, no text, no account number, no QR code, no phone mockup, no logo, no watermark and no resemblance to any real bank.
```

### 10.3. Banner thanh toán tiện ích

```text
Create a 1600x720, 20:9 promotional illustration for convenient everyday payments in a premium digital banking app. Use a tasteful constellation of simple abstract service shapes suggesting electricity, water, mobile and travel, connected by one elegant emerald flow. Keep icons generic and original, not copied from any provider. Reserve the left 48% as quiet deep-navy safe space for Android text and CTA; position all visual interest on the right. No text, no brand logos, no bill amounts, no UI, no QR code, no watermark. Modern, uncluttered and trustworthy.
```

## 11. Prompt tạo illustration và chatbot avatar

### 11.1. Empty transaction history

```text
Create an original empty-state illustration for a premium digital banking app: a refined abstract transaction timeline with three soft neutral nodes and one subtle emerald pulse, communicating “no transactions yet” without sadness or failure. Minimal geometric vector style, deep navy, emerald, mint and light neutral surfaces, transparent background, centered composition, generous whitespace, readable at 160 dp. No text, no logo, no currency symbol, no receipt with readable content, no watermark. Output 1024x1024 transparent PNG.
```

### 11.2. Empty search result

```text
Create an original empty-search illustration for a premium digital banking app: layered abstract data cards and a simple search lens revealing a calm empty space. Minimal geometric vector style, friendly but professional, deep navy, emerald, mint and light neutrals, transparent background, centered, generous whitespace, readable at 160 dp. No person, no text, no logo, no account data, no watermark. Output 1024x1024 transparent PNG.
```

### 11.3. TNBANK AI assistant avatar

```text
Create an original AI assistant avatar for TNBANK, a fictional Vietnamese digital bank. Design a compact abstract character made from the approved TNBANK geometric language: a rounded emerald core, subtle mint signal arcs and one restrained warm-gold detail. It should feel intelligent, calm and trustworthy, not childish, not humanoid and not a robot face. Strong circular silhouette, legible at 32 px, flat vector style with slight tonal depth, transparent background. No text, no speech bubble, no currency symbol, no logo of another company, no watermark. Output 1024x1024 transparent PNG.
```

## 12. Prompt kiểm tra và sửa asset đã tạo

Dùng prompt này cùng asset cần sửa:

```text
Review this asset as a production visual for an Android digital banking app. Preserve the chosen concept but fix any malformed geometry, excessive glow, noisy detail, weak safe space, muddy gradients, low small-size legibility or unintended resemblance to a real financial brand. Remove all generated text, numbers, logos, watermarks, QR-like patterns and fake UI. Keep the approved TNBANK palette and exact requested aspect ratio. Ensure the focal point stays outside the reserved Android text area and that cropping remains safe on narrow phones. Return only the corrected production asset.
```

## 13. Quality gates trước khi đưa asset vào app

- [ ] Logo phân biệt được ở 24dp, bản đơn sắc và nền sáng/tối.
- [ ] Adaptive icon không bị cắt ở circle, squircle, rounded square và teardrop mask.
- [ ] Banner/background không chứa chữ, watermark, fake QR, số tài khoản hoặc logo khác.
- [ ] Android text đặt trên ảnh đạt contrast; nếu cần dùng scrim/gradient overlay từ code.
- [ ] Asset không có chi tiết méo, bàn tay/người lỗi hoặc pattern giống thương hiệu thật.
- [ ] Crop đúng ở 320dp, 360dp, 600dp và landscape; không che CTA/system bars.
- [ ] File đã tối ưu và không gây tăng bộ nhớ/APK bất hợp lý.
- [ ] Có source/license log; asset chưa rõ quyền sử dụng không được đưa vào release.
- [ ] Decorative image không được TalkBack đọc; image có ý nghĩa phải có mô tả ngắn đúng ngữ cảnh.
- [ ] Screenshot trước/sau và quyết định duyệt asset được lưu làm evidence.

## 14. Mốc bàn giao đề xuất

| Mốc | Sản phẩm bàn giao | Điều kiện qua mốc |
|---|---|---|
| M1 | moodboard, token, logo direction, wireframe 3 màn hình | được duyệt trước khi code/asset hàng loạt |
| M2 | component kit + Login + app shell | light/dark, font 130%, loading/error đạt |
| M3 | Customer Home + Account + Transfer + Receipt | dữ liệu thật, OTP/confirmation không regression |
| M4 | Utilities + eKYC + Map + Chat | state đầy đủ, deep link và permission đúng |
| M5 | Officer workspace | role/masking/audit đúng, form tạo customer hoàn chỉnh |
| M6 | polish + regression + evidence | automated test xanh, manual matrix và video đạt |

Không bắt đầu viết lại phần phân tích/báo cáo chỉ để mô tả UI dự kiến. Báo cáo và diagram được cập nhật từ UI/code đã ổn định sau M5; trong quá trình làm chỉ lưu decision log, screenshot và test evidence.
