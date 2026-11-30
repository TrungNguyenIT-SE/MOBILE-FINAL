# EPIC 8B — UI/UX Big Update verification

Ngày xác minh: 30/11/2026

Phạm vi: Android Java/XML của TNBANK. Không thay đổi Worker API, Firebase Rules, role contract, OTP lifecycle, transaction atomicity hoặc provider policy.

## 1. Kết quả đã triển khai

### Design foundation

- Art direction Deep Navy `#071C33`, Emerald `#007D72`, Mint `#A7E8DA`, Warm Gold `#D6A84B` đã được ánh xạ sang semantic color cho light/dark.
- Bổ sung container/outline/navigation/scrim token, radius 20-24dp, hero/card/button/text appearance và responsive spacing hiện có.
- Bổ sung premium card, hero card, tonal/quick-action button, hero/balance/eyebrow typography.
- Adaptive icon đã trỏ sang foreground v2; PNG master vẫn được giữ trong `design/brand/generated`.
- Background/banner/assistant artwork là WebP tối ưu; mọi text, amount và CTA được dựng bằng Android view.

### App shell

- Edge-to-edge theo destination: Splash/Login vẽ brand background dưới status bar; màn hình nội dung nhận safe top inset.
- Status bar icon tự đổi theo branded screen và light/dark mode.
- Offline banner nhận status-bar inset, không che icon hệ thống.
- Bottom navigation có 5 destination thật:
  - Tổng quan → Customer Home.
  - Tài khoản → Account List mới.
  - Thanh toán → Utilities/Payments.
  - Trợ lý → AI Chat.
  - Cá nhân → Customer Profile.
- Account Detail/Security/Map và màn hình Officer không hiển thị customer bottom navigation sai role/context.

### Guest/Auth

- Splash dùng logo master và brand background, giữ nguyên session routing.
- Login có edge-to-edge artwork, logo/wordmark, premium form card, security cue, password toggle, recover flow, loading/error state.
- Không hard-code credential và không đưa secret vào artwork/log.

### Customer Home và Account

- Customer Home có branded balance hero, customer/KYC context, mask mặc định và total balance từ dữ liệu repository.
- Sáu quick action giữ nguyên navigation/role checks.
- Account item được render thành accessible premium card bằng dữ liệu thật.
- Banner dùng artwork không chữ; copy là Android text.
- Account List là destination riêng, có mask toggle, loading/empty/error/retry và CTA chuyển tiền.
- Account Detail có financial hero, section riêng cho checking/saving/mortgage và premium transaction rows.

### Transfer và Utilities

- Transfer được chia thành ba vùng rõ: người nhận, amount/note, confirmation/security.
- Giữ nguyên resolve beneficiary, prepare, confirmation, OTP, face proof, commit và receipt.
- Utilities có brand banner, source/category/item form card, quote, OTP/payment, receipt và history hierarchy.
- Không thay đổi ViewModel hoặc repository contract của hai luồng tiền.

### Security, Map, Chat và Officer

- Security/eKYC hiển thị ba step card: identity/eKYC, device biometric, two-factor authentication.
- Consent, camera, review, rejection, biometric và OTP state giữ nguyên.
- MapLibre nằm trong full-height premium card; attribution, permission, fallback và route action giữ nguyên.
- Chat có assistant avatar, actionable suggestion chips, privacy cue, bubble/provider/error/deep-link state.
- Officer có brand workspace riêng và quick action; create/search/update/KYC/rate flow giữ nguyên IDs và logic.
- Customer Profile, KYC Review và Savings Policy nhận container/token/component mới.

## 2. File chính

- App shell/inset: `ui/MainActivity.java`, `layout/activity_main.xml`, `menu/customer_bottom_navigation.xml`.
- Design system: `values/colors.xml`, `values-night/colors.xml`, `values/dimens.xml`, `values/styles.xml`, `values/themes.xml`.
- Auth/Home: `fragment_splash.xml`, `fragment_login.xml`, `fragment_customer_dashboard.xml`.
- Account: `AccountListFragment.java`, `fragment_account_list.xml`, `fragment_account_detail.xml`.
- Money flow: `fragment_transfer.xml`, `fragment_utilities.xml`.
- Supporting flows: `fragment_security.xml`, `fragment_branch_map.xml`, `fragment_chat.xml`, `fragment_officer_dashboard.xml`.
- Brand assets: `app/src/main/res/drawable-nodpi` và `design/brand/generated/README.md`.

## 3. Test evidence

Đã chạy sau thay đổi cuối:

```text
gradlew testDebugUnitTest lintDebug assembleDebug
BUILD SUCCESSFUL

gradlew connectedDebugAndroidTest
6 tests, 0 skipped, 0 failed
BUILD SUCCESSFUL
```

Thiết bị connected test:

```text
Test runner label: Resizable_Experimental(AVD) - 17
Physical resolution: 1080x2400
```

Các bằng chứng:

- [`login_edge_to_edge.png`](evidence/ui_big_update/login_edge_to_edge.png): Login cuối cùng, edge-to-edge, không PII.
- [`login.png`](evidence/ui_big_update/login.png): ảnh chẩn đoán trước khi sửa destination-aware top inset.
- `app/build/reports/lint-results-debug.html`: lint report local, không commit build output.
- `app/build/reports/androidTests/connected`: connected-test report local.

## 4. Các bất biến đã giữ

- Customer balance/account number vẫn mask mặc định.
- Account List và Customer Home chỉ cho role customer.
- Bottom navigation không tạo đường tắt bỏ qua role guard.
- Transfer vẫn bắt buộc prepare → OTP/high-value proof → commit.
- Utilities vẫn dùng prepare/OTP/commit hiện có.
- Chat deep link vẫn đi qua Navigation graph/role validation.
- Không thay Worker endpoint, Firebase Rules, secret hoặc production decision.

## 5. Backlog trước khi đánh dấu EPIC 8B hoàn tất

### Cần manual evidence

- [ ] Đăng nhập customer dev và chụp Home, Account List/Detail, Transfer, Utilities, Chat, Security, Map ở light/dark.
- [ ] Đăng nhập officer dev và chụp workspace, create/search customer, KYC review và Savings Policy.
- [ ] Kiểm tra 320dp, 360dp, 600dp, landscape/multi-window; font 130% và 200%.
- [ ] Chạy TalkBack focus order và Accessibility Scanner trên các luồng tiền/security.
- [ ] Kiểm tra launcher mask circle/squircle/teardrop và logo 24dp/48dp.
- [ ] Profile scroll/memory bằng thiết bị thật hoặc profiler; xác nhận ảnh không gây OOM.

### Polish/data contract còn thiếu

- [ ] Customer Home avatar/notification, account carousel, spending insight và recent transactions.
- [ ] QR payment khi có nghiệp vụ/data contract tương ứng.
- [ ] Pull-to-refresh và skeleton có reduced-motion behavior.
- [ ] Transaction filter chips, group theo ngày và safe receipt sharing.
- [ ] Money input formatter trực tiếp, fee/status chip và thống nhất receipt timestamp.
- [ ] Utilities favorites/recent/search catalog.
- [ ] Map bottom sheet chi tiết chi nhánh.
- [ ] Officer KPI/action queue, customer list/filter/status chip và audit log view.
- [ ] Tách create/edit customer thành wizard; giữ date picker `dd/MM/yyyy` và ISO API.

Các mục trên không được giả bằng dữ liệu hard-code chỉ để làm đẹp screenshot. Chỉ triển khai khi có model/repository hoặc scope rõ; đến lúc đó EPIC 8B giữ trạng thái `[-]` thay vì `[x]` toàn bộ.
