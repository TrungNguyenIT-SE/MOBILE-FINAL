# Prompt tạo background TNBANK an toàn cho nội dung UI

## 1. Tiêu chuẩn bắt buộc

- Tỷ lệ dọc `9:20`, kích thước tối thiểu `1440 x 3200 px`.
- Chỉ tạo ảnh nền trừu tượng, không dựng màn hình ứng dụng, điện thoại hoặc card UI.
- Vùng trung tâm 70% khung hình phải rất ít chi tiết vì đây là vùng đặt form, số dư và danh sách.
- Vùng trên cùng 15% và dưới cùng 12% phải yên tĩnh để không xung đột status bar và bottom navigation.
- Màu nền thuộc dải sáng, độ tương phản cục bộ thấp; không đặt mảng tối, vật thể sắc nét hoặc điểm sáng ngay sau chữ.
- Không chứa logo, chữ, số, tiền tệ, QR, thẻ ngân hàng, khuôn mặt hoặc thương hiệu ngân hàng khác.
- Xuất `WebP`, ưu tiên dung lượng dưới 500 KB sau khi resize; giữ PNG gốc để chỉnh sửa.
- Khi tích hợp, luôn phủ một lớp trắng/surface mờ khoảng 82-92% phía trên ảnh. Card chứa dữ liệu vẫn dùng nền gần như đặc 96-100%.

## 2. Prompt Aurora xanh ngọc

```text
Create a premium abstract portrait background for a Vietnamese digital banking mobile application named TNBANK, 9:20 aspect ratio, 1440x3200 pixels. Use an extremely soft pearl-white base with subtle deep-navy, teal and mint aurora ribbons flowing only near the outer edges. Keep the central 70 percent almost empty, bright and low-detail for readable financial forms, account balances and transaction lists. Keep the top 15 percent and bottom 12 percent visually quiet for Android system bars and bottom navigation. Add very faint translucent curves inspired by secure data flow and calm water, with soft diffusion, no hard edges, no focal object, no dramatic lighting. Premium, trustworthy, calm, contemporary Vietnamese fintech aesthetic, restrained and elegant, suitable behind white translucent Material Design cards. Local contrast must remain very low and all decorative elements must stay below approximately 12 percent visual opacity. No text, no logo, no numbers, no bank cards, no currency, no people, no phone mockup, no interface elements. Seamless visual balance, accessible background, content-first design.
```

## 3. Prompt Sen vàng thanh lịch

```text
Create an elegant abstract portrait background for a high-end Vietnamese mobile banking app, 9:20 aspect ratio, 1440x3200 pixels. Start with a warm ivory and pearl-white background. Add extremely subtle abstract lotus-petal curves using muted champagne gold, pale jade and soft teal, placed mainly in the far top-left and bottom-right corners. The center 70 percent must remain clean, bright, calm and nearly texture-free so dark navy text and white banking cards remain perfectly readable. The top 15 percent and bottom 12 percent must contain no focal detail. Use soft frosted-glass diffusion, delicate gradients and refined Vietnamese cultural inspiration without literal flowers or ornamental clutter. Professional, trustworthy, luxurious but minimal, modern digital banking design. Decorative contrast below 10-12 percent opacity. No text, no logo, no currency symbols, no QR codes, no people, no bank card, no device frame, no UI mockup, no sharp pattern, no dark patch behind content.
```

## 4. Prompt Kiến trúc tương lai tối giản

```text
Generate a sophisticated light portrait background for a premium digital bank mobile application, 9:20 aspect ratio, 1440x3200 pixels. Use a cool off-white base with very faint architectural arcs and layered translucent glass planes inspired by secure financial infrastructure. Colors: pearl white, mist blue, desaturated navy and a tiny champagne-gold accent. Place geometry only along the outer 15 percent edges; preserve a large uninterrupted central safe area for forms and transaction content. No element may compete with dark text. Use soft ambient light, low local contrast, subtle depth, smooth gradients and no visible noise. The result should feel as polished as a leading banking application while remaining original and brand-neutral. No text, no logo, no numbers, no currency, no payment card, no person, no city photo, no phone mockup, no interface component, no high-contrast line, no black region.
```

## 5. Negative prompt dùng chung

```text
text, letters, typography, logo, watermark, bank name, currency symbol, money, coins, credit card, QR code, phone frame, app screenshot, UI card, buttons, people, faces, hands, city photograph, landscape photograph, busy pattern, sharp geometry, high contrast, black background, dark center, bright hotspot, neon saturation, heavy texture, grain, clutter, strong shadows, low resolution, compression artifacts
```

## 6. Kiểm tra trước khi đưa vào ứng dụng

- Thu nhỏ về màn hình 360 x 800 dp và đặt thử chữ navy cỡ 14sp ở giữa; chữ phải đọc được ngay.
- Kiểm tra cả khi màn hình có 10-15 dòng danh sách và khi bàn phím mở.
- Không dùng ảnh nếu chi tiết nền trông giống nút bấm hoặc trạng thái cảnh báo.
- Sau khi chuyển WebP, kiểm tra không banding gradient, không làm tăng thời gian cold start và không vượt ngân sách APK.
- Tên asset đề xuất: `bg_app_aurora.webp`, `bg_app_lotus.webp`, `bg_app_architecture.webp`.
