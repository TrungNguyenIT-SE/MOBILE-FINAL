# TNBANK Brand Identity v2 — Asset manifest

Ngày tạo: 30/11/2026

Công cụ tạo: built-in image generation

Art direction: Deep Navy `#071C33`, Emerald `#007D72`, Mint `#A7E8DA`, Warm Gold `#D6A84B`

## File nguồn

| File PNG master | Kích thước | Nền | Vai trò |
|---|---:|---|---|
| `tnbank_logo_master_v2.png` | 1254x1254 | transparent | logo master/identity anchor |
| `ic_launcher_foreground_v2.png` | 1254x1254 | transparent | adaptive launcher foreground candidate |
| `bg_login_v2.png` | 941x1672 | opaque | Login background 9:16 |
| `bg_home_hero_v2.png` | 1672x941 | opaque | Customer Home hero 16:9 |
| `banner_savings_v2.png` | 1870x841 | opaque | savings banner, copy safe area bên trái |
| `banner_secure_transfer_v2.png` | 1870x841 | opaque | secure-transfer banner, copy safe area bên trái |
| `banner_utilities_v2.png` | 1881x836 | opaque | utilities banner, copy safe area bên trái |
| `empty_transactions_v2.png` | 1536x1024 | transparent | transaction empty state |
| `empty_search_v2.png` | 1536x1024 | transparent | search empty state |
| `ai_assistant_avatar_v2.png` | 1254x1254 | transparent | chatbot avatar |
| `empty_transactions_v3.png` | 1254x1254 | transparent | corrective flat candidate sau QA |
| `ai_assistant_avatar_v3.png` | 1254x1254 | transparent | corrective simplified candidate sau QA |

## File production Android

Bản tối ưu nằm tại `app/src/main/res/drawable-nodpi`:

- `tnbank_logo_master_v2.webp` — lossless, 1024x1024.
- `ic_launcher_foreground_v2.webp` — lossless, 1024x1024.
- `bg_login_v2.webp` — quality 86, 941x1672.
- `bg_home_hero_v2.webp` — quality 86, 1600x900.
- `banner_savings_v2.webp` — quality 86, 1600x720.
- `banner_secure_transfer_v2.webp` — quality 86, 1600x720.
- `banner_utilities_v2.webp` — quality 86, 1600x720.
- `empty_transactions_v2.webp` — lossless alpha, 1024x683.
- `empty_search_v2.webp` — lossless alpha, 1024x683.
- `ai_assistant_avatar_v2.webp` — lossless alpha, 512x512.
- `empty_transactions_v3.webp` — lossless alpha, 768x768; corrective candidate.
- `ai_assistant_avatar_v3.webp` — lossless alpha, 512x512; corrective candidate.

## Prompt provenance

Prompt gốc và negative constraints được lưu trong [`docs/UI_BIG_UPDATE_PLAN_AND_PROMPTS.md`](../../../docs/UI_BIG_UPDATE_PLAN_AND_PROMPTS.md), mục 8-11. Khi thực thi, mỗi prompt được chuẩn hóa theo schema của công cụ và giữ các ràng buộc quan trọng:

- nhận diện nguyên bản cho ngân hàng hư cấu TNBANK;
- không sao chép logo/trade dress ngân hàng thật;
- không sinh text, số tiền, QR, CTA hoặc watermark trong artwork;
- banner/background có vùng an toàn cho Android text;
- asset trong suốt phải giữ alpha thực;
- logo master v2 là identity reference cho toàn bộ asset sau đó.

## Trạng thái duyệt

- [x] Đã tạo và lưu PNG master vào workspace.
- [x] Đã tạo WebP production, không ghi đè asset cũ.
- [x] Đã xác nhận kích thước và kênh alpha theo metadata.
- [x] Đã render-check WebP production; phát hiện artifact ở empty-transaction/avatar v2 và giữ bản sửa v3 riêng, không ghi đè.
- [ ] Vector hóa logo và làm sạch path ở kích thước nhỏ.
- [ ] Kiểm tra adaptive icon với circle/squircle/teardrop mask.
- [ ] Kiểm tra crop, contrast và memory trên emulator/device.
- [ ] Duyệt light/dark và tích hợp vào component/layout.
- [ ] Chọn dứt điểm v2/v3 cho empty-transaction và AI avatar sau khi đặt trên surface thật; nếu alpha fringe còn nhìn thấy thì chuyển hai asset nhỏ này sang VectorDrawable sạch.
- [ ] Chụp before/after evidence sau khi hoàn thành UI Big Update.

Không xóa hoặc thay asset hiện tại cho đến khi các mục duyệt còn lại hoàn thành.
