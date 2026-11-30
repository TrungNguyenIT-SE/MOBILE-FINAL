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
- Bottom navigation cao 80dp, icon 24dp và dùng item padding mặc định Material; nhãn không bị cắt và viewport nội dung không bị thu hẹp quá mức.
- Account Detail/Security/Map và màn hình Officer không hiển thị customer bottom navigation sai role/context.
- Feedback không còn là chữ đỏ rời rạc: error/success/warning/info dùng banner 72dp có icon, container + stroke semantic, title đậm, body và live region. Field validation vẫn gắn vào ô sai; lỗi nghiệp vụ như sai credential, thiếu số dư và OTP sai hiển thị ở cấp form.

### Guest/Auth

- `Theme.SplashScreen` đã được gắn trực tiếp cho launcher Activity: cold start dùng nền navy và splash plate TNBANK, không còn starting window trắng.
- In-app Splash dùng gradient navy/emerald, glow, white/gold logo plate, wordmark, tagline và progress đồng bộ với native Splash; session routing không đổi.
- Login bỏ cách đặt logo navy trực tiếp trên nền tối. Logo/wordmark được khóa thành brand lockup tương phản cao, premium form card, security cue, password toggle, recover flow, loading/error state.
- Không hard-code credential và không đưa secret vào artwork/log.

### Customer Home và Account

- Customer Home có branded balance hero, customer/KYC context, mask mặc định và total balance từ dữ liệu repository.
- Mã khách hàng và eKYC nằm trong hai identity card có nhãn/value tách biệt; các mã `NOT_SUBMITTED`, `SUBMITTED`, `APPROVED`, `REJECTED`, `RESUBMISSION_REQUIRED` được ánh xạ sang nội dung tiếng Việt thay vì hiển thị raw backend code.
- Sáu quick action giữ nguyên navigation/role checks.
- Sáu quick action có icon vector, white surface, outline/elevation và touch target 88dp thay cho các khối tonal phẳng.
- Account item được render thành accessible premium card bằng dữ liệu thật.
- Banner dùng artwork không chữ; copy là Android text.
- Account List là destination riêng, có mask toggle, loading/empty/error/retry và CTA chuyển tiền.
- Account Detail có financial hero, section riêng cho checking/saving/mortgage và premium transaction rows.

### Transfer và Utilities

- Transfer có branded header và stepper 1-2-3; nội dung tiếp tục chia thành ba vùng rõ: người nhận, amount/note, confirmation/security.
- Giữ nguyên resolve beneficiary, prepare, confirmation, OTP, face proof, commit và receipt.
- Utilities có brand banner artwork-only 148dp; copy nằm ở header riêng nên không còn chữ dài chồng lên icon trong ảnh. Source/category/item form card, quote, OTP/payment, receipt và history giữ hierarchy rõ.
- Không thay đổi ViewModel hoặc repository contract của hai luồng tiền.

### Security, Map, Chat và Officer

- Security/eKYC hiển thị ba step card: identity/eKYC, device biometric, two-factor authentication.
- Consent, camera, review, rejection, biometric và OTP state giữ nguyên.
- MapLibre dùng OpenFreeMap Liberty vector primary, CARTO light raster fallback, attribution theo provider, premium header/full-height card và màu nền offline thay cho GL surface đen.
- `tile.openstreetmap.org` đã bị loại vì probe ngày 30/11/2026 xác nhận NXDOMAIN trên cả Windows và AVD. Primary/fallback mới đều phân giải được và trả HTTP 200 trên chính mạng kiểm thử.
- Có timeout 12 giây, automatic provider failover, loading và lỗi/nút tải lại basemap riêng.
- Tọa độ do thiết bị/AVD cung cấp luôn được tôn trọng. Nếu ngoài bán kính phục vụ 120 km, camera zoom vào vị trí đó, hiển thông báo và khóa route; chỉ dùng fallback TP.HCM khi quyền/location provider không cung cấp được tọa độ.
- Danh sách chi nhánh demo cục bộ hiển thị ngay khi Worker/DNS lỗi; route API lỗi sẽ dựng tuyến và ETA ước tính đến chi nhánh gần nhất với cảnh báo rõ, không giả là route chính xác.
- Vị trí người dùng/tham chiếu dùng marker tâm tròn navy/teal; chi nhánh dùng ghim vàng có biểu tượng ngân hàng. Legend trên map giúp phân biệt mà không chỉ dựa vào màu; vector được rasterize sang bitmap trước khi giao cho MapLibre.
- Chat có assistant avatar, actionable suggestion chips, privacy cue và deep-link state; nhãn `Bạn`/`TNBANK Assistant` nằm ngoài bubble, provider routing nội bộ không hiển thị cho người dùng, giá trị chuỗi `null` không còn sinh nút hành động.
- Officer có brand banner và lưới 4 thẻ nghiệp vụ có icon; create/search form ẩn mặc định, chỉ mở một khu vực theo lựa chọn và giữ state khi xoay màn hình. Create/search/update/KYC/rate contract và role guard không đổi.
- Password reset dùng branded Material dialog, inline validation + feedback banner và privacy copy; Android đặt Firebase Auth language code `vi`. Template email phía Firebase có checklist riêng trong `docs/FIREBASE_PASSWORD_RESET_BRANDING.md`.
- Customer Profile có branded hero, avatar initials, identity card và contact card; KYC Review và Savings Policy nhận container/token/component mới.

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

- [`splash_native_final.png`](evidence/ui_big_update/splash_native_final.png): native Android Splash, nền navy và logo đúng nhận diện.
- [`login_final_v2.png`](evidence/ui_big_update/login_final_v2.png): Login v2, brand lockup tương phản cao, không PII.
- Profile v2 đã được kiểm tra trực quan trên AVD; screenshot không commit vì chứa tên, customer ID, số điện thoại và địa chỉ của tài khoản dev.
- [`transfer_final.png`](evidence/ui_big_update/transfer_final.png): Transfer v2 có branded header và stepper.
- [`map_final_offline.png`](evidence/ui_big_update/map_final_offline.png): Map v2 khi AVD mất DNS; nền sáng, camera TP.HCM và marker fallback vẫn hoạt động.
- [`map_provider_fixed.png`](evidence/ui_big_update/map_provider_fixed.png): authenticated AVD evidence sau sửa provider; có đường, sông, nhãn TP.HCM và branch marker, native requests HTTP 200.
- [`login_edge_to_edge.png`](evidence/ui_big_update/login_edge_to_edge.png): Login trước remediation v2, dùng đối chiếu inset.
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
- [x] Map online-tile + marker evidence đã đạt trên authenticated AVD sau đổi OpenFreeMap; còn route polyline/current-location thực trên thiết bị trong vùng phục vụ.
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
