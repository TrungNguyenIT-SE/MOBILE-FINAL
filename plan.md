# KẾ HOẠCH THỰC HIỆN ĐỒ ÁN CUỐI KỲ MOBILE JAVA

> Dự án: Ứng dụng mobile banking Android  
> Nền tảng: Android native, Java, XML  
> Quy mô nhóm: 2-3 thành viên  
> Ngày lập kế hoạch: 24/11/2026  
> Trạng thái hiện tại: EPIC 0-8 đã có vertical slice Android/Worker/Rules; Worker + Rules/Indexes đã deploy Dev/Staging/Production; Android/Worker unit, lint, emulator integration, Rules, concurrency và 6/6 connected tests đạt. Mã nguồn đã initial push lên `https://github.com/TrungNguyenIT-SE/MOBILE-FINAL.git`; clean clone và [GitHub Actions run #7](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46334471017) sau cải thiện form tạo customer đều xanh. Groq primary + Cloudflare Workers AI fallback đã cấu hình/deploy/smoke live; navigation đã chuyển sang MapLibre + OpenStreetMap không cần Google Billing/API key. EPIC 8B đã có premium vertical slice cho design system, Splash/Login, app shell 5 mục, Customer Home, Account, Transfer, Utilities, Security, Map, Chat và Officer. **EPIC 5B đã có implementation nền tảng:** Hub 2x3, sáu destination, shared checkout/OTP, seat hold Firestore và adapter VNPay Sandbox v2.1.0 gồm Payment URL/Return/IPN/QueryDR; chưa được tuyên bố Product Done cho tới khi cấu hình merchant Staging, chạy evidence end-to-end và hoàn tất các màn domain nâng cao còn ghi `[-]/[ ]`. Còn authenticated manual evidence, responsive/font/TalkBack matrix, một số polish nâng cao, quyết định OTP/payment production, Google Play và bộ phân tích/diagram/report/video.
> Nguồn yêu cầu: [FinalProject_2026_2027.pdf](./FinalProject_2026_2027.pdf) và [Marking.xlsx](./Marking.xlsx)

## 1. Mục đích của tài liệu

Tài liệu này là kế hoạch tổng thể từ A-Z để nhóm:

- Hiểu đúng và không bỏ sót yêu cầu trong đề bài.
- Ưu tiên xây dựng sản phẩm chạy được, đủ chức năng và ổn định trước.
- Hoàn thiện phân tích, diagram và báo cáo từ implementation thực tế sau khi sản phẩm đã ổn định.
- Vẫn bảo đảm đủ bằng chứng cho toàn bộ trọng số chấm điểm.
- Xây dựng ứng dụng Android Java có thể chạy, demo và công bố.
- Quản lý tiến độ, phân công, kiểm thử, tài liệu và rủi ro.
- Tạo bằng chứng rõ ràng cho từng tiêu chí trong rubric.

Quy ước checklist:

- `[ ]`: chưa thực hiện.
- `[-]`: đang thực hiện.
- `[x]`: đã hoàn thành và có bằng chứng.
- Hạng mục sản phẩm chỉ được đánh dấu `[x]` khi đạt Product Definition of Done ở mục 5.1.
- Hạng mục bàn giao chỉ được đánh dấu `[x]` khi đạt Submission Definition of Done ở mục 5.2.

### 1.1. Thứ tự ưu tiên không được đảo ngược

1. Khởi tạo app và vertical slice cài/chạy được.
2. Hoàn thành P0: profile, security, account, transaction và payment.
3. Hoàn thành P1: utilities, navigation và chatbot.
4. Kiểm thử, hardening, UI polish và tạo release candidate.
5. Phát hành Google Play production/public càng sớm càng tốt.
6. Dựng lại phân tích, class diagram, ERD, use case và solution diagram từ code/database đã ổn định.
7. Viết báo cáo, quay video và chuẩn bị bảo vệ.

Ngoại lệ duy nhất: trước khi code phần tiền, role, eKYC và OTP, nhóm phải chốt quy tắc bảo mật, data contract và transaction boundary tối thiểu. Đây là thiết kế phục vụ implementation, không phải giai đoạn viết báo cáo.

## 2. Phân tích yêu cầu gốc

### 2.1. Bài toán

Nhóm phải xây dựng một ứng dụng mobile banking cho Android. Tên ngân hàng và tên ứng dụng do nhóm tự chọn. Ứng dụng phải phục vụ hai vai trò là khách hàng và nhân viên ngân hàng, có phân quyền, có dữ liệu bền vững và hỗ trợ các nghiệp vụ tài chính chính.

### 2.2. Bảy nhóm chức năng bắt buộc

1. **User profiles**
   - Hai vai trò: customer và bank officer.
   - Giao diện và quyền hạn khác nhau.
   - Officer tạo tài khoản cho customer.
   - Officer chỉnh sửa dữ liệu customer theo yêu cầu.
   - Customer xem và chỉnh sửa thông tin ngân hàng của mình trong phạm vi cho phép.

2. **Security requirements**
   - Màn hình đăng nhập.
   - eKYC để xác minh khách hàng/người dùng.
   - Hỗ trợ thu thập dữ liệu sinh trắc, ví dụ chụp/quét khuôn mặt và tải ảnh lên hệ thống.
   - Giao dịch giá trị cao phải xác minh danh tính bằng ảnh/sinh trắc.
   - Mọi giao dịch phải vượt qua 2FA/OTP trước khi được ghi bền vững vào cơ sở dữ liệu.

3. **Account management**
   - Ba loại tài khoản: checking, saving, mortgage.
   - Mỗi loại có màn hình/thông tin phù hợp riêng.
   - Xem số dư checking và saving.
   - Xem lãi suất và lợi nhuận theo tháng của saving.
   - Officer cập nhật lãi suất theo chính sách ngân hàng.
   - Xem khoản phải trả hằng tháng hoặc hai tuần một lần của mortgage.
   - Xem lịch sử giao dịch.
   - Nạp và rút tiền.

4. **Transaction management**
   - Kiểm tra giao dịch hợp lệ và được phép trước khi lưu.
   - Chuyển tiền nội bộ cùng ngân hàng.
   - Chuyển tiền liên ngân hàng.
   - Tích hợp dịch vụ thanh toán như VNPay hoặc Stripe.
   - Tuân thủ toàn bộ yêu cầu bảo mật ở trên.

5. **Utilities**
   - Thanh toán hóa đơn điện và nước.
   - Nạp tiền điện thoại.
   - Mua vé máy bay, vé xem phim, đặt phòng khách sạn hoặc thanh toán sản phẩm thương mại điện tử.

6. **Navigation**
   - Xác định và hiển thị vị trí người dùng trên bản đồ.
   - Hiển thị các chi nhánh ngân hàng gần đó.
   - Đề xuất đường đi bộ ngắn nhất đến chi nhánh gần nhất.

7. **AI chatbot**
   - Màn hình chat hỏi đáp.
   - Trả lời câu hỏi tài chính/nghiệp vụ.
   - Trả về liên kết/deep link đến chức năng phù hợp.
   - Tối thiểu hỗ trợ: nạp tiền điện thoại, thanh toán hóa đơn, xem giao dịch trong tháng và các hoạt động tài chính khác.

### 2.3. Yêu cầu kỹ thuật và bàn giao

- Nhóm 2-3 thành viên.
- Android app hoàn thành toàn bộ business requirements.
- Toàn bộ dữ liệu phải được lưu trong database.
- SQLite được chấp nhận, cloud database như Firebase được ưu tiên.
- Ứng dụng phải được triển khai lên Google Play Store để người dùng có thể tải, cài đặt và sử dụng.
- Báo cáo dự án phải có:
  - Analysis and Design.
  - Nguyên lý, pattern và practice đã áp dụng.
  - Class diagrams.
  - ER/database diagrams.
  - Use cases.
  - Solution/component/infrastructure diagrams nếu có.
  - Implementation: cấu trúc code và công nghệ.
  - User Interface: trình bày toàn bộ chức năng.
- Video demo trình bày các tính năng của app.

## 3. Phân tích rubric và chiến lược điểm

### 3.1. Cơ cấu điểm

| Nhóm tiêu chí | Điểm tối đa | Tỷ trọng | Mục tiêu |
|---|---:|---:|---|
| Architecture | 1.0 | 10% | Kiến trúc/công nghệ rõ ràng, đầy đủ, có lý do lựa chọn |
| Analysis & Design | 3.0 | 30% | Class diagram đúng; UI chuyên nghiệp; database design đầy đủ |
| Features | 5.0 | 50% | Các tính năng hoạt động ổn định và đầy đủ |
| Báo cáo, demo | 1.0 | 10% | Theo mẫu Khoa, gọn gàng, chặt chẽ, không lỗi, có tài liệu tham khảo |
| **Tổng** | **10.0** | **100%** | Mục tiêu nội bộ: 9.0-10.0 |

Chi tiết 5 điểm Features:

| Feature | Điểm tối đa | Mức ưu tiên |
|---|---:|---|
| User profiles | 1.0 | P0 |
| Security requirements | 1.0 | P0 |
| Account management | 0.5 | P0 |
| Transaction management | 1.0 | P0 |
| Utilities | 0.5 | P1 |
| Navigation | 0.5 | P1 |
| Chatbot | 0.5 | P1 |

### 3.2. Cách hiểu mức chấm

- Mức 1: không làm, làm cho có hoặc không xây dựng được ứng dụng.
- Mức 2: có làm nhưng thiếu, sơ sài hoặc còn nhiều sai sót.
- Mức 3: nội dung đầy đủ, đúng, giao diện chuyên nghiệp và chức năng chạy ổn định.
- Mục tiêu của nhóm là mức 3 cho tất cả tiêu chí, không chỉ dừng ở việc có màn hình.

### 3.3. Bất thường trong `Marking.xlsx`

Không sửa file rubric gốc nếu giảng viên chưa yêu cầu. Khi tự chấm, phải lưu ý:

1. Ô `F9` dùng `=SUM(F10:F15)`, bỏ sót ô `F16` của Chatbot.
2. Ô `F18` dùng `=SUM(F3,F5,F9,F17)`, lấy `F3` thay vì `F4`, vì vậy bỏ sót Architecture.
3. `F13` đang có sẵn giá trị `0`, các ô tự đánh giá khác để trống.
4. Dòng báo cáo được đánh số `6/` dù các nhóm hiển thị trước đó là 1, 2, 3. Đây là lỗi đánh số trình bày, không làm thay đổi trọng số.
5. Tổng trọng số ở cột B vẫn đúng là 10.0.

Biện pháp: dùng bảng tự chấm độc lập trong mục 18 của tài liệu này; không phụ thuộc vào công thức cột F.

## 4. Phạm vi, giả định và nguyên tắc

### 4.1. Giả định lập kế hoạch

- Chưa có deadline chính thức; lộ trình mẫu là 8 tuần.
- Nhóm sử dụng Android Studio, Java và XML theo yêu cầu môn học.
- Với app Android mobile mới nộp Google Play tại thời điểm lập kế hoạch, `targetSdk` tối thiểu là Android 16/API 36. Kiểm tra lại Play Console ngay khi tạo project nếu thời điểm nộp thay đổi.
- Loại và ngày tạo tài khoản Play Console chưa được cung cấp. Nếu là personal account tạo sau 13/11/2023, kế hoạch phải dành tối thiểu 14 ngày closed test với ít nhất 12 tester opt-in liên tục trước khi xin production access.
- Cloud backend ưu tiên Firebase vì đề bài khuyến khích cloud database.
- Cloudflare Workers Free là backend API chính; Workers KV Free lưu ảnh eKYC private đã nén cho phạm vi demo; trong chatbot, Groq là AI provider chính và Workers AI là provider dự phòng. Các vai trò Cloudflare này phải tách binding, secret và adapter rõ ràng.
- Firestore là nguồn sự thật mạnh cho order, payment, challenge và hold; Workers KV eventual-consistency chỉ dùng cho ảnh eKYC/cache catalog không quan trọng, tuyệt đối không dùng để khóa ghế/phòng/tồn kho hoặc quyết định trạng thái tiền.
- Thanh toán, OTP, eKYC, vé và khách sạn được demo trong sandbox/test mode khi không có tài khoản đối tác thực.
- Không lưu thông tin thẻ thô, OTP, API secret hoặc mật khẩu trong app/database.
- Số dư, ledger và trạng thái giao dịch là dữ liệu nhạy cảm; client không được tự ý ghi trực tiếp.

### 4.2. Phạm vi demo hợp lý

- Tích hợp thực với Firebase, MapLibre/OpenStreetMap + route service và một payment sandbox.
- Các nhà cung cấp điện, nước, viễn thông, chuyến bay, phim và khách sạn có thể dùng catalog demo trong database, nhưng quy trình đặt/thanh toán phải chạy end-to-end.
- eKYC được thực hiện ngay trong luồng Officer mở khách hàng: chụp đủ hai mặt CCCD, khách hàng trực tiếp hoàn thành active-liveness và tạo mẫu khuôn mặt 128 chiều bằng MobileFaceNet trên thiết bị. Chỉ khi phiên eKYC đủ ba điều kiện mới được tạo Firebase Auth, hồ sơ, tài khoản thanh toán bắt buộc và các tài khoản tùy chọn khách yêu cầu. Ảnh CCCD lưu private trong Workers KV; face template lưu server-only trong Firestore. Giao dịch từ `10.000.000 VND` bắt buộc OTP trước, sau đó active-liveness và đối chiếu mẫu khuôn mặt trong app; không phụ thuộc `BIOMETRIC_STRONG`/Class 3 của thiết bị. Face proof vẫn gắn UID + transfer + OTP proof, có TTL và chỉ dùng một lần. Đây là face matching phục vụ đồ án/demo, không tuyên bố đạt chuẩn Face ID hoặc chống giả mạo cấp ngân hàng thương mại.
- Chatbot không được tự thực hiện giao dịch. Chatbot chỉ giải đáp, truy xuất dữ liệu được phép và điều hướng. Giao dịch vẫn phải qua màn hình xác nhận và 2FA.

### 4.3. Nguyên tắc thực hiện

- Thứ tự ưu tiên thực thi: **sản phẩm chạy được -> đủ bảy nhóm chức năng -> bảo mật và ổn định -> phát hành -> phân tích/diagram -> báo cáo/video**.
- Chỉ làm thiết kế tối thiểu trước khi code: ranh giới hệ thống, role/permission, data contract và quy tắc giao dịch. Class diagram, use-case document và báo cáo chi tiết được hoàn thiện sau feature freeze để khớp code thực tế.
- Xây luồng dọc hoàn chỉnh trước, sau đó mới mở rộng các chức năng và polish giao diện.
- Trong giai đoạn làm sản phẩm, mỗi feature phải có implementation, test và bằng chứng thô. Screenshot, test result và quyết định kỹ thuật được lưu ngay; phần phân tích và báo cáo được tổng hợp sau.
- Logic tiền tệ quan trọng phải ở backend tin cậy; UI chỉ gửi yêu cầu và hiển thị kết quả.
- Không merge code chưa build, chưa review hoặc làm hỏng luồng P0.
- Mỗi tuần phải có APK/AAB cài được và demo increment.

## 5. Definition of Done hai cấp

### 5.1. Product Definition of Done

Một user story/feature được xem là hoàn thành về sản phẩm khi thỏa tất cả:

- [ ] Acceptance criteria đã đạt.
- [ ] UI có loading, empty, success, error và retry state phù hợp.
- [ ] Quyền truy cập đúng cho customer/officer/guest.
- [ ] Dữ liệu được validate ở client và backend.
- [ ] Không có secret trong source code/repository.
- [ ] Có unit test cho logic quan trọng.
- [ ] Có integration/UI test hoặc test case thủ công có bằng chứng.
- [ ] Không crash trong happy path và các edge case chính.
- [ ] Chạy được trên ít nhất một emulator và một thiết bị Android thật.
- [ ] Code đã được thành viên khác review.
- [ ] Có bằng chứng thô tối thiểu: screenshot/screen recording, test result hoặc log đã redact.

### 5.2. Submission Definition of Done

Một feature chỉ hoàn thành về hồ sơ nộp khi đã Product Done và thỏa thêm:

- [ ] Phân tích yêu cầu và use case khớp hành vi thực tế của app.
- [ ] Class diagram, ERD, component/deployment diagram liên quan khớp code và database cuối.
- [ ] Screenshot và mô tả UI đã đưa vào báo cáo.
- [ ] Test evidence được gắn với requirement ID.
- [ ] Traceability matrix đã liên kết yêu cầu -> code -> test -> evidence -> phần báo cáo.
- [ ] Kịch bản video/demo bao phủ feature.

## 6. Kiến trúc đề xuất

### 6.1. Lựa chọn tổng thể

Sử dụng **MVVM + Repository + Use Case gọn nhẹ**, kết hợp backend serverless:

```text
Android UI (Activity/Fragment/XML)
        |
ViewModel + UI State
        |
Use Cases / Domain Rules
        |
Repository Interfaces
        |
Firebase / Cloudflare API / Payment / MapLibre + route adapters
        |
Cloudflare Worker + Firebase Spark (Auth + Firestore) + private Workers KV Free
        |
AI Provider Router: Groq primary -> Cloudflare Workers AI fallback
```

Lý do:

- MVVM phù hợp Android Java, tách UI khỏi dữ liệu và dễ test.
- Repository tách SDK nhà cung cấp khỏi nghiệp vụ.
- Use case giữ quy tắc giao dịch, quyền và validation không bị rải rác trong Fragment.
- Firebase Spark cung cấp Auth và Firestore trong hạn mức miễn phí.
- Cloudflare Worker là ranh giới tin cậy cho Admin Auth, audit, OTP, balance, ledger, payment callback và AI secret; credential Google chỉ nằm trong Worker Secret.
- Workers KV Free thay Firebase Storage/R2 subscription cho ảnh eKYC demo; Android nén JPEG tối đa khoảng 2 MB, mỗi environment dùng namespace private riêng và chỉ Worker được truy cập.
- Firestore transaction phù hợp làm nguồn sự thật cho order/payment/hold cần serializable isolation; KV eventual-consistency chỉ dùng cho dữ liệu không cần atomicity.
- VNPay được cô lập sau Worker adapter để Android không giữ secret, Return/IPN không được tin trước HMAC + đối chiếu order, và có thể thay provider mà không sửa domain/UI checkout.

### 6.2. Công nghệ dự kiến

| Lớp | Công nghệ | Mục đích |
|---|---|---|
| Ngôn ngữ app | Java | Theo yêu cầu môn học |
| UI | XML, Material Components, ViewBinding | Giao diện native, an toàn khi truy cập view |
| Architecture | Android ViewModel, LiveData, Repository | Quản lý state và phân tách trách nhiệm |
| Navigation | Navigation Component + deep links | Luồng màn hình và liên kết từ chatbot |
| Identity | Firebase Authentication | Đăng nhập và danh tính |
| Database | Cloud Firestore | Dữ liệu cloud, realtime khi cần |
| File | Cloudflare Workers KV Free private qua backend-authorized access | Ảnh eKYC đã nén, không public URL; giới hạn demo 1 GB/account |
| Backend | Cloudflare Workers Free | Admin Auth, nghiệp vụ tiền, OTP, payment, audit và AI proxy |
| Maps | MapLibre Native + OpenStreetMap style + Valhalla | Bản đồ, chi nhánh, tuyến đi bộ; không cần Billing/API key |
| Payment | TNBANK internal ledger + VNPay Sandbox v2.1.0 qua Cloudflare Worker | Thanh toán demo có HMACSHA512, IPN, Return URL, đối soát và chống ghi trùng; không để secret trong APK |
| AI primary | Groq API qua backend adapter | Provider ưu tiên cho mọi chatbot request khi còn quota và hoạt động bình thường |
| AI fallback | Cloudflare Workers AI qua REST API hoặc Worker binding | Tự động tiếp quản khi Groq hết quota/rate limit hoặc tạm thời không khả dụng |
| AI routing | Backend AI Provider Router + response normalization + intent/deep-link mapping | Không lộ API key; Android không phụ thuộc schema riêng của từng provider |
| Testing | JUnit, Mockito, Espresso, Firebase Emulator Suite | Unit, UI và integration test |
| CI | GitHub Actions hoặc CI tương đương | Build, lint, unit test |

Không khóa version trong kế hoạch. Khi khởi tạo project, chọn các version stable tương thích với Android Studio/Gradle hiện tại và ghi lại trong `libs.versions.toml` hoặc Gradle config.

### 6.3. Package structure dự kiến

```text
com.tnbank.mobile
|-- app
|-- core
|   |-- common
|   |-- security
|   |-- validation
|   `-- navigation
|-- data
|   |-- model
|   |-- remote
|   |-- local
|   |-- mapper
|   `-- repository
|-- domain
|   |-- model
|   |-- repository
|   `-- usecase
|-- ui
|   |-- auth
|   |-- customer
|   |-- officer
|   |-- accounts
|   |-- transfer
|   |-- utilities
|   |   |-- hub
|   |   |-- bills
|   |   |-- topup
|   |   |-- flights
|   |   |-- movies
|   |   |-- hotels
|   |   |-- shopping
|   |   `-- checkout
|   |-- map
|   |-- chatbot
|   `-- common
`-- worker
```

### 6.4. Quy tắc kiến trúc bắt buộc

- Fragment không truy cập Firestore trực tiếp.
- ViewModel không giữ tham chiếu View/Activity.
- Model database không được dùng nguyên xi trong UI nếu có dữ liệu nhạy cảm.
- Mọi thay đổi số dư phải thông qua backend transaction/atomic operation.
- Mọi giao dịch có idempotency key để chống ghi trùng.
- Dùng số nguyên đơn vị nhỏ nhất cho tiền, ví dụ VND nguyên; không dùng `double` cho số tiền.
- Thời gian do server tạo, không tin timestamp từ client.
- Tất cả thao tác officer nhạy cảm phải ghi audit log.
- Android gửi Firebase ID token tới Worker; Worker xác minh token, đọc role/status tin cậy và chỉ sau đó dùng service account gọi Google Admin REST.
- `GOOGLE_SERVICE_ACCOUNT_JSON` và Web API key theo từng Firebase project được lưu bằng Cloudflare Worker Secret, không nằm trong APK/Git/wrangler config.
- Android app chỉ gọi một chatbot backend endpoint của nhóm; không gọi trực tiếp Groq hay Cloudflare Workers AI.
- Backend định nghĩa chung `AiProvider`/`AiResult`; `GroqProvider` và `CloudflareWorkersAiProvider` chỉ là adapter. Model ID, timeout, retry và thứ tự provider nằm trong server-side configuration, không hardcode trong APK.
- `GROQ_API_KEY`, `CLOUDFLARE_API_TOKEN` và `CLOUDFLARE_ACCOUNT_ID` chỉ lưu trong secret manager/environment của backend. Cloudflare dùng API token giới hạn quyền thay vì Global API Key.

## 7. Mô hình vai trò và phân quyền

| Hành động | Guest | Customer | Officer |
|---|:---:|:---:|:---:|
| Đăng nhập/quên mật khẩu | ✓ | ✓ | ✓ |
| Xem/sửa hồ sơ của chính mình |  | ✓ | ✓ |
| Tạo hồ sơ customer |  |  | ✓ |
| Sửa hồ sơ customer |  |  | ✓, có audit |
| Thu thập/kiểm tra eKYC khi mở khách hàng |  | Khách hàng trực tiếp quét mặt | ✓, Officer thao tác mở hồ sơ |
| Xem tài khoản của mình |  | ✓ | Theo nghiệp vụ |
| Xem tài khoản customer bất kỳ |  |  | ✓, giới hạn + audit |
| Tạo giao dịch |  | ✓ | Chỉ khi nghiệp vụ cho phép |
| Chỉnh lãi suất saving |  |  | ✓ |
| Quản lý chi nhánh/catalog demo |  |  | ✓ |
| Xem audit log |  |  | Officer được cấp quyền |

Checklist:

- [ ] Viết permission matrix chi tiết đến từng collection/API.
- [x] Dùng custom claims + document `users` làm nguồn role/status tin cậy; Rules/Worker đối chiếu và client không được tự đổi role.
- [-] Firestore Rules đã test; Workers KV chỉ bind vào Worker và API authorization đã test guest/cross-customer, chờ cloud UI evidence.
- [-] Test truy cập chéo giữa hai customer: Rules + Worker emulator integration đạt; chờ authenticated staging/device evidence.
- [-] Test customer không truy cập màn hình/API officer qua deep link: connected navigation/API tests đạt; chờ authenticated cloud/device evidence.

## 8. Thiết kế dữ liệu

### 8.1. Thực thể cốt lõi

| Thực thể/collection | Thuộc tính chính | Ghi chú |
|---|---|---|
| `users` | uid, role, status, createdAt | Danh tính chung |
| `customerProfiles` | customerId, fullName, dob, phone, address, kycStatus | PII, giới hạn truy cập |
| `officerProfiles` | officerId, branchId, permissions | Hồ sơ nhân viên |
| `kycSubmissions` | ownerId, imageRefs, status, reviewerId, reviewedAt | Không public URL |
| `bankAccounts` | accountId, ownerId, type, currency, status, balance | Balance chỉ backend ghi |
| `savingsPolicies` | policyId, rate, effectiveFrom, createdBy | Lịch sử lãi suất |
| `mortgageSchedules` | accountId, frequency, amountDue, nextDueDate | Monthly/biweekly |
| `beneficiaries` | ownerId, bankCode, accountNo, displayName | Mã hóa/che thông tin khi hiển thị |
| `transactions` | id, type, amount, status, source, destination, createdAt, idempotencyKey | Header giao dịch |
| `ledgerEntries` | transactionId, accountId, direction, amount | Double-entry/tổng debit = credit |
| `authChallenges` | challengeId, uid, purpose, expiresAt, attempts, status | Không lưu OTP plain text |
| `paymentAttempts` | provider, reference, status, callbackHash | Đối soát payment cũ; sẽ migration sang `paymentIntents`/`paymentEvents` ở EPIC 5B |
| `billers` | type, code, name, status | Điện/nước/viễn thông |
| `utilityOrders` | ownerId, category, lineItemsSnapshot, pricingSnapshot, fulfillmentData, holdId, status, paymentStatus, paymentMethod, expiresAt, transactionId | Order dùng chung cho sáu tiện ích; giá và trạng thái do backend quyết định |
| `paymentIntents` | orderId, ownerId, provider, environment, txnRef, amountMinor, currency, pricingSnapshotHash, securityProofId, idempotencyKey, status, expiresAt, providerTransactionNo, responseCode | Một ý định thanh toán cho một order; unique `txnRef`, idempotent, bind đúng snapshot/2FA |
| `paymentEvents` | paymentIntentId, eventType, sanitizedPayloadHash, createdAt | Nhật ký append-only cho Return/IPN/query; không lưu secret hoặc dữ liệu thẻ |
| `seatHolds`/`bookingHolds`/`inventoryHolds` | ownerId, resourceRefs, orderId, expiresAt, status | Firestore transaction giữ ghế/phòng/tồn kho; `expiresAt` được kiểm tra chủ động, TTL chỉ là cleanup tùy chọn chứ không quyết định availability |
| `catalogItems` | category, title, price, metadata | Flight/movie/hotel/e-commerce demo |
| `orders` | buyerId, items, total, status, transactionId | Quy trình đặt mua |
| `branches` | name, address, latitude, longitude, openingHours | Dữ liệu bản đồ |
| `chatSessions` | ownerId, createdAt | Phân tách theo user |
| `chatMessages` | sessionId, role, content, intent, deepLink | Không lộ dữ liệu không cần thiết |
| `auditLogs` | actorId, action, target, beforeHash, afterHash, time | Bất biến từ client |

### 8.2. Quy tắc dữ liệu

- [ ] Chọn quy ước ID và document path.
- [ ] Lập data dictionary: tên field, kiểu, bắt buộc, validate, nhạy cảm.
- [ ] Vẽ ERD/logical data model đầy đủ quan hệ.
- [x] Định nghĩa/deploy composite index cần thiết trong `firestore.indexes.json`; route nearby tính server-side từ branch data, chat truy cập theo owner/session.
- [ ] Xác định chính sách retention cho eKYC, chat và audit.
- [ ] Tạo seed data ổn định cho demo.
- [ ] Tạo script/emulator fixture để khôi phục demo nhanh.
- [x] Unit + emulator integration assert double-entry debit/credit cân bằng cho transfer và utility/reversal.

## 9. Product backlog và acceptance criteria

### EPIC 0 - Nền tảng dự án

- [x] Chốt tên app/ngân hàng là TNBANK, logo, màu và typography; cập nhật đồng bộ tên chính thức ngày 25/11/2026.
- [x] Khởi tạo Android Java project; application ID production đã khóa là `com.tnbank.mobile`.
- [x] Chốt `minSdk`, `targetSdk`, orientation và supported devices.
- [x] Thiết lập debug/staging/release build types.
- [x] Tách Firebase dev/staging/prod: `tnbank-c223d`, `tnbank-staging`, `tnbank-production`; ba config khớp application ID, Google Services Plugin/Firebase BoM/Auth/Firestore đã tích hợp và xử lý thành công cho cả ba variant.
- [x] Thêm ViewBinding, Navigation, Material theme.
- [x] Tạo base UI state, error model, logger và network monitor.
- [x] Thiết lập Git, branching, PR template, issue template, `.gitignore`.
- [x] Thiết lập CI build + unit test + lint.
- [x] Viết `README.md` cách setup, secret config và chạy project.

Acceptance:

- [x] Clean clone từ GitHub đã cài dependency, đạt 38/38 Worker unit test + lint và Android `testDebugUnitTest lintDebug assembleDebug` ngày 29/11/2026 sau khi cấp local Firebase debug config/SDK path theo hướng dẫn.
- [x] [GitHub Actions run #3 attempt 2](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46244944584) xanh ngày 29/11/2026 sau khi nâng Android action v4, khóa Node 24.13/npm 11 và cấu hình repository secret `FIREBASE_DEBUG_GOOGLE_SERVICES_JSON_BASE64`; APK/report artifact đã upload.
- [x] App mở được splash -> login, không crash. Đã cold-start APK debug trên emulator, xác nhận Login hiển thị và không có fatal log ngày 25/11/2026.

Kết quả kiểm chứng chi tiết: `docs/EPIC0_VERIFICATION.md`.

### EPIC 1 - Authentication, profiles và role

- [-] Login email/password đã triển khai; officer login đạt live smoke cả ba môi trường, chờ evidence Android UI trên thiết bị thật.
- [-] Logout và session restore đã triển khai; chờ smoke test với Firebase Development thật.
- [-] Email password-recovery flow đã triển khai; chờ xác minh email delivery trên môi trường thật.
- [-] Route customer và officer tới dashboard khác nhau, có role guard; đã kiểm thử local/emulator.
- [-] Customer xem hồ sơ đã triển khai và kiểm thử local/emulator.
- [-] Customer chỉ sửa `phone/address`; Firestore Rules allowlist đã có test.
- [-] Officer tạo Auth user/profile qua Worker + Identity Toolkit Admin REST; đạt live smoke Dev/Staging/Production, chờ Android device evidence.
- [x] Officer luôn tạo `CHECKING` cùng khách hàng; `SAVING`/`MORTGAGE` là tùy chọn. UI không cho bỏ `CHECKING`, Worker từ chối request thiếu `CHECKING`, unit/build/lint đạt.
- [-] Officer tìm chính xác customer theo mã/email qua Worker API có audit; đạt emulator và live cloud smoke.
- [-] Officer sửa profile qua allowlist và audit trước/sau; đạt emulator và live cloud smoke.
- [x] Quản lý customer dùng máy trạng thái rõ ràng: `ACTIVE -> LOCKED` khi vô hiệu hóa, chỉ `LOCKED -> ACTIVE` mới được kích hoạt lại; xóa customer chuyển tombstone nội bộ sang `DELETED` và xóa Firebase Auth identity để đăng nhập giống tài khoản chưa đăng ký. Chỉ cho phép xóa khi toàn bộ số dư/dư nợ bằng 0; audit/ledger vẫn được giữ.
- [x] Email của customer `DELETED` được giải phóng/anonymize trong tombstone; có compatibility cleanup cho bản cũ chỉ disable Auth. Officer có thể tạo customer mới cùng email, tìm kiếm sẽ ưu tiên UID mới không `DELETED`, và luồng login → bắt buộc đổi mật khẩu → tải account đã đạt emulator integration.
- [x] Customer do Officer tạo có `mustChangePassword=true`; lần đăng nhập đầu bị điều hướng bắt buộc đổi mật khẩu. Bốn tiêu chí được kiểm tra realtime, chuyển xanh khi đạt và có thanh độ mạnh; Worker và Firestore Rules chặn dữ liệu/chức năng cho tới khi hoàn tất.

Acceptance:

- [-] Customer không thể truy cập officer UI bằng menu, deep link hay API: đạt navigation/API tests local; chờ test cloud và thiết bị thật.
- [-] Customer A không xem/sửa dữ liệu Customer B: đạt Rules + integration emulator; chờ staging smoke test.
- [-] Officer tạo customer cùng tài khoản thanh toán `CHECKING` bắt buộc; khách có thể yêu cầu mở thêm `SAVING`/`MORTGAGE`. Có thể ghi nhận tiền mặt nộp ban đầu vào Checking ngay khi tạo. Backend tạo transaction + double-entry ledger + audit, không gán số dư ở client; chờ evidence end-to-end từ Android UI.
- [x] Địa chỉ Customer/Officer dùng chung bộ chọn hành chính hai cấp hiện hành: 34 Tỉnh/Thành phố → Phường/Xã/Đặc khu → Số nhà, tên đường; không tiếp tục yêu cầu Quận/Huyện theo cấu trúc cũ sau 01/07/2025.
- [-] Mọi sửa đổi nhạy cảm có actor/time/target trong audit: đạt emulator assertion và live cloud flow; chờ evidence báo cáo/UI.

Kết quả, ma trận acceptance và các blocker để đạt Definition of Done: `docs/EPIC1_VERIFICATION.md`.

### EPIC 2 - eKYC, sinh trắc và 2FA

- [x] Luồng mở khách hàng của Officer bắt buộc có đủ mặt trước/mặt sau CCCD (chụp bằng camera hoặc chọn ảnh JPG/PNG từ thư viện để demo trên điện thoại/AVD). ML Kit OCR kiểm tra cấu trúc CCCD Việt Nam, đúng mặt trước/sau và chân dung ở mặt trước ngay trên thiết bị; ảnh thường, nhầm mặt hoặc không đọc được bị chặn trước bước quét mặt. Khách hàng phải hoàn thành đăng ký khuôn mặt trước khi nút tạo khách hàng có hiệu lực.
- [-] Xin camera permission đúng thời điểm cho chụp CCCD và active-liveness đã triển khai; chọn ảnh dùng trình chọn ảnh hệ thống/document provider nên không xin quyền đọc toàn bộ thư viện. Preview camera trước của liveness được hiệu chỉnh không phản chiếu trái/phải; chờ evidence deny/allow và webcam trên AVD/thiết bị thật.
- [x] Hai ảnh CCCD được kiểm tra MIME/magic bytes/kích thước, upload vào Workers KV private theo phiên eKYC; Firestore chỉ lưu private key/metadata và không tạo public URL.
- [x] MobileFaceNet chạy on-device tạo embedding 128 chiều đã chuẩn hóa; Worker chỉ chấp nhận phiên cùng Officer, chưa hết hạn, đủ hai ảnh và mẫu hợp lệ, sau đó consume phiên trong lúc tạo khách hàng.
- [x] Hồ sơ khách hàng mới có eKYC `APPROVED` và `faceTemplates/{uid}` server-only ngay khi tạo thành công; khách hàng không cần tự nộp lại eKYC sau lần đăng nhập đầu tiên.
- [x] Ngưỡng giao dịch giá trị cao `HIGH_VALUE_THRESHOLD_MINOR=10000000` nằm trong config backend theo environment.
- [x] Xác thực giao dịch cao dùng face proof trong app, không gọi `BiometricPrompt` và không yêu cầu thiết bị/AVD có sinh trắc Class 3. Worker chỉ phát proof sau khi face embedding khớp mẫu eKYC và OTP proof còn hiệu lực.
- [-] Active-liveness cho giao dịch cao dùng CameraX + ML Kit: ưu tiên camera trước và tự fallback sang camera sau/webcam khi AVD không khai báo camera trước; preview được hiệu chỉnh không phản chiếu. Luồng yêu cầu duy nhất một khuôn mặt, tracking ID, khoảng cách tối thiểu, thử thách ngẫu nhiên trái/phải/lên/xuống, trở về chính diện giữa các bước và timeout. Frame cuối tạo MobileFaceNet embedding; Worker so cosine similarity với mẫu eKYC bằng ngưỡng cấu hình `FACE_MATCH_THRESHOLD=0.72`. Còn webcam AVD và thiết bị thật smoke evidence.
- [x] Chuyển tiền có hai nhánh xác thực bắt buộc: khi Smart OTP tắt/chưa cài thì gửi và nhập SMS OTP; khi Smart OTP bật thì nhập PIN 6 số để tạo mã Smart OTP ngay trong app, không chờ SMS. PIN chỉ lưu dạng HMAC có salt + pepper phía Worker, so sánh constant-time, khóa 15 phút sau 5 lần sai; cả hai loại OTP đều có TTL, attempt limit, binding transfer và chống replay. SMS hiện dùng delivery mô phỏng trong môi trường Spark/demo cho tới khi có nhà cung cấp SMS production.
- [x] Luồng giao dịch cao được tách thành năm màn: người nhận → số tiền/nội dung → Smart OTP/SMS OTP → quét khuôn mặt → biên lai. Backend chỉ cho tạo biometric challenge sau khi đã phát hành OTP proof hợp lệ.
- [x] Chỉ commit giao dịch cao khi OTP proof và face proof cùng owner/transfer, chưa hết hạn, chưa dùng và được consume nguyên tử cùng balance/ledger.

Acceptance:

- [x] OTP sai/hết hạn/đã dùng bị từ chối; OTP sai không tạo transaction/ledger.
- [x] Bấm submit/commit nhiều lần chỉ tạo một transaction và trả lại cùng receipt.
- [x] Transaction nhỏ qua OTP; transaction từ 10 triệu xác thực OTP trước rồi mới active-liveness + face matching trong app. OTP proof và face proof chỉ dùng một lần, được ràng buộc với nhau và consume cùng Firestore transaction.
- [-] Ảnh eKYC chỉ đọc qua Worker authorization/KV binding, không sinh public URL; guest/cross-customer integration bị từ chối và cloud unauth 3/3 trả 401, chờ authenticated cloud UI evidence.

Kết quả, giới hạn và blocker để đạt Definition of Done: `docs/EPIC2_VERIFICATION.md`.

### EPIC 3 - Account management

- [x] Khách hàng có thể tự mở 1-2 loại tài khoản còn thiếu tại trang Tài khoản. Luồng bắt buộc eKYC `APPROVED`, đồng ý điều khoản, OTP `OPEN_ACCOUNT` 6 số có TTL và consumption marker dùng một lần; backend chặn loại đã sở hữu và mở trùng do request đồng thời.
- [x] Officer có thể mở bổ sung chỉ những loại tài khoản customer còn thiếu. Mỗi account mới có số tài khoản riêng, số dư ban đầu 0, uniqueness marker và audit log; không thay đổi account cũ.
- [x] Màn hình Tìm &amp; quản lý của Officer hiển thị từng tài khoản, số tài khoản, số dư, trạng thái và 20 giao dịch gần nhất; mỗi lần xem đều ghi audit `CUSTOMER_VIEWED`.
- [-] Dashboard và trang Tài khoản hiển thị ba thẻ premium đồng bộ nhưng có nhận diện riêng: thanh toán navy/teal, tiết kiệm emerald, khoản vay thế chấp tím than; tên loại/trạng thái đều được Việt hóa, số nhạy cảm che mặc định và Mortgage không bị cộng nhầm vào tổng tài sản. UI/Worker/emulator đạt, chờ authenticated cloud UI evidence.
- [-] Checking detail có số dư, trạng thái, lịch sử, `Nạp tiền tại quầy`/rút; Customer Home giữ CTA nạp tiền. Khi Officer tạo khách hàng có thể nhập khoản nộp ban đầu tại quầy; cả hai luồng đều tạo deposit transaction/ledger, tuyệt đối không gán balance ở Android hoặc sửa tay Firestore. Build/test đạt, chờ cloud manual evidence.
- [-] Saving detail có số dư, lãi suất hiệu lực, lợi nhuận tháng và lịch sử; công thức/test biên đạt, chờ cloud manual evidence.
- [-] Mortgage detail có dư nợ, khoản phải trả, tần suất monthly/biweekly, số kỳ/năm và kỳ tiếp theo; build/test đạt, chờ dữ liệu cloud thực tế.
- [-] Officer tạo savings rate có effective date, idempotency và audit bất biến; integration đạt, chờ cloud manual evidence.
- [-] Transaction history có phân trang tối đa 20 mục/trang, filter thời gian/loại/trạng thái; integration đạt và composite index đã deploy 3/3, chờ authenticated cloud UI evidence.
- [-] Deposit flow dùng transaction Firestore, idempotency key và double-entry ledger; integration đạt, chờ authenticated cloud UI evidence.
- [-] Withdraw flow kiểm tra loại/trạng thái tài khoản, số dư, hạn mức mỗi lần/ngày và cạnh tranh đồng thời; integration đạt, chờ authenticated cloud UI evidence.
- [x] Format VND không phần thập phân và ngày giờ theo `Asia/Ho_Chi_Minh` nhất quán; unit test đạt.

Acceptance:

- Ba loại account có ba view/thông tin phù hợp, không chỉ đổi tiêu đề.
- Savings profit được tính bằng quy tắc đã ghi trong báo cáo và có test biên.
- Withdraw vượt available balance bị từ chối.
- Lịch sử hiển thị đúng sau mỗi giao dịch.

Kết quả, API/data contract, ma trận acceptance, bằng chứng test và các việc còn chờ: `docs/EPIC3_VERIFICATION.md`.

### EPIC 4 - Transaction management

- [x] Form chuyển nội bộ.
- [x] Form chuyển liên ngân hàng.
- [x] Chọn ngân hàng nhận từ danh sách code được backend sandbox hỗ trợ (`TNBANK`, `VCB`, `BIDV`, `ACB`); thay đổi loại/ngân hàng/số tài khoản sẽ hủy kết quả lookup cũ. Chỉ sau khi API xác nhận người nhận tồn tại, UI mới hiển thị và cho nhập số tiền, nội dung, lưu người thụ hưởng và bước tạo OTP.
- [x] Chọn/lưu người thụ hưởng.
- [x] Xác thực tên người nhận theo dữ liệu demo/API.
- [x] Validate source, destination, amount, currency, balance, limit và account status.
- [x] Confirmation screen che số tài khoản phù hợp.
- [x] 2FA trước commit.
- [x] Atomic balance update + ledger entries.
- [x] Trạng thái pending/success/failed/reversed.
- [x] Receipt có transaction ID, time, amount, parties và status.
- [x] Adapter payment sandbox nội bộ với signed callback/webhook đã hoàn thành để chứng minh trust boundary.
- [ ] Tích hợp nhà cung cấp thực tế VNPay Sandbox v2.1.0, Return/IPN/QueryDR và Custom Tabs theo EPIC 5B; không được dùng trạng thái `[x]` của adapter nội bộ để tuyên bố VNPay đã hoàn tất.
- [x] Idempotency và retry an toàn.
- [x] Daily/per-transaction limit do backend kiểm tra.
- [x] Tra cứu chuyển nội bộ theo đúng số tài khoản TNBANK; tài khoản không tồn tại bị từ chối và chỉ mở phần số tiền/nội dung sau khi resolve thành công.
- [x] Sau commit chuyển tiền, refresh danh sách tài khoản/số dư; emulator integration đối soát source giảm và destination tăng đúng bằng số tiền giao dịch.

Acceptance:

- Hai yêu cầu đồng thời không làm số dư âm hoặc double-spend.
- Debit và credit cân bằng.
- Callback giả hoặc sai chữ ký bị từ chối.
- Mất mạng sau submit có thể tra cứu lại trạng thái, không tạo giao dịch trùng.

Kết quả, API/data contract, bằng chứng test/deploy và việc manual còn chờ: `docs/EPIC4_VERIFICATION.md`.

### EPIC 5 - Utilities

- [x] Danh sách nhà cung cấp điện/nước.
- [x] Nhập mã khách hàng và tra hóa đơn demo.
- [x] Thanh toán hóa đơn qua luồng confirmation + OTP.
- [x] Nạp tiền điện thoại theo nhà mạng/mệnh giá.
- [x] Catalog chuyến bay demo và đặt vé.
- [x] Catalog phim/suất chiếu demo và đặt vé.
- [x] Catalog khách sạn/phòng demo và đặt phòng.
- [x] Catalog e-commerce demo và thanh toán sản phẩm.
- [x] Lưu order/receipt và hiển thị trong lịch sử.
- [x] Receipt thanh toán trả `sourceAccountId` + `balanceAfterMinor`; Android cập nhật số dư ngay khi commit thành công rồi đồng bộ lại với backend.
- [x] Lịch sử tiện ích khử trùng theo `orderId` và hiển thị bằng receipt card; lịch sử tài khoản phân biệt tiền vào/ra, đối tác, trạng thái, thời gian và số dư sau giao dịch.

Acceptance:

- Tất cả nhóm tiện ích trong PDF đều có luồng demo truy cập được.
- Ít nhất thanh toán hóa đơn và một order catalog chạy end-to-end tới receipt.
- Không trừ tiền nếu order/payment thất bại; nếu đã trừ phải có reversal được ghi nhận.

Kết quả, security invariants, bằng chứng test/deploy và việc manual còn chờ: `docs/EPIC5_VERIFICATION.md`.

### EPIC 5B - Utilities & Payments Big Update: premium super-app + VNPay Sandbox

> Trạng thái: **đang triển khai, đã đạt hardened vertical slice ngày 03/12/2026 nhưng chưa Product Done**. Hub/sáu destination, high-value OTP + face, atomic hold cho phim/flight/hotel/shopping, chống hóa đơn trùng, cancel và VNPay trust boundary đã có automated evidence. Android unit/lint/build, connected `8/8`, Worker lint + `52/52`, Rules `8/8` và integration lặp `3/3` đều xanh. Worker Staging version `a5d6942f-521e-435a-8b0c-ef6bcc0bf52e` đã deploy và Android App Link được hệ điều hành xác minh. Gate còn chặn: Staging chưa có merchant secret VNPay, chưa có payment evidence thật và chưa hoàn tất toàn bộ UI domain/manual accessibility bên dưới.

#### 5B.0. Kết quả implementation hiện có và phần còn mở

- [x] Hub premium lưới 2x3 theo đúng thứ tự sáu tiện ích, icon riêng và bottom navigation giữ đúng tab khi vào luồng con.
- [x] Sáu Navigation destination/deep link riêng: `bills`, `topup`, `flights`, `movies`, `hotels`, `shopping`; chatbot allowlist đã đồng bộ route mới và regression Worker xanh.
- [x] Shared checkout Java/XML dùng ViewModel/LiveData/Repository: catalog từ server, tài khoản nguồn, hai phương thức TNBANK/VNPay, confirmation, OTP sáu ô, trạng thái lỗi/thành công và result screen lấy lại trạng thái từ server.
- [x] Worker tự định giá lại catalog, không tin amount client; order idempotent; thanh toán nội bộ cập nhật ledger atomically; VNPay không tác động số dư TNBANK.
- [x] Phim có seat map accessible cơ bản và Firestore transaction giữ 1-8 ghế trong 5 phút; `seatHolds/movieSeatLocks` không dùng KV và client bị Rules chặn ghi trực tiếp.
- [x] VNPay Sandbox v2.1.0 có HMACSHA512 server-side, mức tối thiểu 5.000 VND, Payment URL sau 2FA, IPN kiểm tra chữ ký/merchant/amount/txnRef, Return chỉ hiển thị và result screen đối soát bằng IPN/QueryDR.
- [x] QueryDR dùng POST JSON và chuỗi ký pipe-delimited đúng thứ tự đặc tả; response phải qua HMAC, merchant, txnRef và amount trước khi cập nhật Firestore.
- [x] Flight/hotel/shopping dùng Firestore transaction giữ capacity/tồn kho; cancel idempotent giải phóng lock, fulfillment atomically chuyển lock sang `FULFILLED`, integration race không oversell.
- [x] Hóa đơn có unique reference theo provider/customer/period; hai commit đồng thời cùng order trả cùng transaction, hóa đơn đã trả bị chặn và không đổi số dư.
- [x] VNPay phân biệt `PENDING`, `FAILED` và trạng thái có khả năng đã trừ/đảo tiền; code `07` và `04/05/06/09` đi vào `REFUND_PENDING`/manual review thay vì báo thất bại sai.
- [-] Sáu luồng đã chạy tới checkout/receipt chung và có trình bày riêng theo domain; các màn search/filter/detail/cart/passenger/range-date/QR nâng cao vẫn là backlog P1 được giữ nguyên bên dưới.
- [x] High-value từ 10 triệu đã nối OTP proof → active-liveness/face proof; proof bind owner/order/pricing/amount/payment method, hết hạn và được consume atomically cho cả TNBANK/VNPay.
- [ ] Cấu hình `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` bằng Worker secret ở Staging, đăng ký HTTPS Return/IPN, rồi lưu evidence success/fail/cancel/pending/duplicate/forged/QueryDR. Không lưu secret trong Git, APK hoặc tài liệu.
- [-] Emulator Rules 8/8, Worker end-to-end/concurrency lặp 3/3 và connected device 8/8 đã đạt. Connected hiện chứng minh auth/navigation/face engine, chưa thay thế sáu happy-path Utilities có đăng nhập; manual TalkBack/font 200%/320dp/dark mode và ảnh evidence vẫn còn mở.

#### 5B.1. Mục tiêu, phạm vi và nguyên tắc sản phẩm

- [x] Khi chọn tab `Thanh toán`, mở `Utilities Hub` có đúng **6 mục theo thứ tự**: `Thanh toán hóa đơn`, `Nạp tiền điện thoại`, `Mua vé máy bay`, `Mua vé xem phim`, `Đặt phòng khách sạn/nhà nghỉ`, `Mua sắm`.
- [x] Mỗi mục là một destination và luồng nghiệp vụ riêng, không tiếp tục dồn category, catalog, OTP và receipt vào cùng một form dài.
- [-] Sáu trải nghiệm dùng chung nhận diện TNBANK, top bar, typography, trạng thái, checkout và receipt; đã có domain panel/mood riêng cơ bản nhưng art direction nâng cao vẫn cần visual QA thủ công.
- [x] Tối đa 2 lần chạm từ Customer Home đến màn hình bắt đầu của mỗi tiện ích; có sáu deep link riêng và Back đúng Navigation stack.
- [x] Dữ liệu chuyến bay, rạp phim, khách sạn, sản phẩm và vé được gắn `SANDBOX`/demo trong catalog, result và QR; không tuyên bố là tồn kho hoặc vé thật.
- [x] Giữ Java/XML, Navigation Component, ViewModel/LiveData/Repository, Firebase và Cloudflare Worker; Fragment không trực tiếp định giá, giữ chỗ, trừ tiền hoặc ký VNPay.
- [x] Giá, phí, khuyến mãi, availability, TTL và kết quả thanh toán phải do backend xác nhận; client chỉ hiển thị snapshot đã định danh bằng quote/order ID.
- [x] Giữ hai phương thức thanh toán tách biệt: `Tài khoản TNBANK` dùng ledger + Smart OTP/SMS OTP hiện có; `VNPay Sandbox` dùng cổng ngoài. Một order không được bị trừ cả hai nơi.
- [x] Cả sáu tiện ích dùng chung secure checkout/payment component trong `PremiumUtilityFragment`, hỗ trợ TNBANK/VNPay theo backend; Worker fail-closed khi thiếu config, amount tối thiểu hoặc hold không hợp lệ.
- [x] **Cả hai phương thức đều phải qua confirmation + 2FA của TNBANK** theo FR-03 trước khi tạo tác động tài chính. Order draft/quote/hold được phép lưu trước 2FA để vận hành luồng, nhưng không được chuyển `PAID/FULFILLED`, trừ tiền, phát vé, nạp điện thoại hoặc tạo Payment URL VNPay khi chưa có security proof hợp lệ.
- [x] Order từ `10.000.000 VND` trở lên phải qua OTP/Smart OTP rồi active-liveness + face matching theo EPIC 2 trước khi thanh toán bằng bất kỳ phương thức nào; đổi amount, line item, owner hoặc payment method làm vô hiệu proof cũ.
- [x] Security proof bind `uid + orderId + pricingSnapshotHash + amountMinor + currency + paymentMethod + expiresAt`, chỉ dùng một lần và được consume atomically khi debit nội bộ hoặc khi phát hành VNPay payment intent; emulator integration kiểm chứng cả TNBANK và VNPay.

#### 5B.2. Kiến trúc màn hình và điều hướng

- [x] Tách `UtilitiesFragment` thành Hub và sáu destination domain; checkout/result dùng shared component để tránh nhân bản logic bảo mật:
  - `UtilitiesHubFragment`.
  - `BillPaymentFragment`.
  - `MobileTopUpFragment`.
  - `FlightBookingFragment`.
  - `MovieBookingFragment` và `MovieSeatSelectionFragment`.
  - `HotelBookingFragment`.
  - `ShoppingFragment`, `ProductDetailFragment` và `ShoppingCartFragment`.
  - `UtilityCheckoutFragment`, `PaymentMethodFragment`, `PaymentPendingFragment`, `PaymentResultFragment` và `UtilityOrderDetailFragment` dùng chung.
- [x] Hub dùng lưới 2 cột x 3 thẻ, sáu icon vector riêng, nhãn ngắn; không chèn chữ vào banner bitmap.
- [x] Deep-link allowlist nội bộ: `tnbank://utilities/bills`, `/topup`, `/flights`, `/movies`, `/hotels`, `/shopping` và `tnbank://utilities/orders/{orderId}`; backend kiểm tra owner trước khi trả dữ liệu. Kết quả thanh toán ngoài dùng HTTPS Android App Link; AVD/package manager đã xác minh host Staging với certificate fingerprint đúng build.
- [x] `UtilityFeatureViewModel` lưu item/reference/unit/date/end-date/payment/seats/domain options và order ID bằng `SavedStateHandle`; restore luôn lấy lại order từ server.
- [x] Luồng as-built: `Khám phá/nhập yêu cầu → chọn kết quả → kiểm tra chi tiết → giữ chỗ/quote → checkout → phương thức thanh toán → pending/result → receipt/order detail`.

#### 5B.3. Trải nghiệm 1 - Thanh toán hóa đơn

- [ ] Landing page có nhóm nhà cung cấp bằng icon rõ: điện, nước, Internet/truyền hình và các biller demo được đề bài cho phép; ưu tiên điện/nước trong vertical slice đầu tiên.
- [ ] Hiển thị nhà cung cấp gần đây, mã khách hàng đã lưu và CTA `Thêm mã khách hàng`; cho phép dán/quét mã nếu triển khai camera nhưng không bắt buộc permission để dùng form.
- [ ] Sau tra cứu, hiển thị card hóa đơn gồm tên khách hàng đã che một phần, kỳ hóa đơn, hạn thanh toán, tiền dịch vụ, phí, tổng tiền và trạng thái `Chưa thanh toán/Đã thanh toán/Quá hạn`.
- [ ] Chỉ mở checkout sau khi lookup hợp lệ; chống trả tiền hai lần bằng bill reference + kỳ hóa đơn + idempotency key.
- [ ] Sau thành công, tạo biên nhận có mã giao dịch, biller, kỳ, tổng tiền, nguồn thanh toán và nút lưu/tra cứu; hỗ trợ nhắc kỳ sau ở mức local notification nếu đủ thời gian.
- [ ] Art direction: navy/teal đáng tin cậy, layout như hóa đơn số, phân cấp tổng tiền rõ; không trang trí lấn át dữ liệu.

#### 5B.4. Trải nghiệm 2 - Nạp tiền điện thoại

- [ ] Lưới nhà mạng có logo hợp lệ và source/license manifest; số điện thoại được format, nhận diện nhà mạng ở mức demo và cho sửa thủ công khi đầu số chuyển mạng giữ số.
- [ ] Có số gần đây/người nhận đã lưu; chỉ xin quyền Contacts khi người dùng chủ động chọn danh bạ, từ chối quyền vẫn nhập tay bình thường.
- [ ] Tách trả trước/trả sau nếu catalog hỗ trợ; mệnh giá dạng chip `10.000–500.000đ`, giá bán/khuyến mãi lấy từ server quote, không hard-code làm nguồn tin cậy ở client.
- [ ] Xác nhận rõ số nhận, nhà mạng, mệnh giá, phí/chiết khấu và tổng thanh toán trước khi chọn phương thức.
- [ ] Chặn số sai định dạng, mệnh giá không khả dụng, quote hết hạn và double tap; receipt hiển thị số đã che, mệnh giá và mã tham chiếu.
- [ ] Art direction: gradient năng động theo dịch vụ nhưng hierarchy và CTA vẫn theo TNBANK; không để màu nhà mạng làm mất tương phản.

#### 5B.5. Trải nghiệm 3 - Mua vé máy bay

- [ ] Form tìm kiếm có `Một chiều/Khứ hồi`, sân bay đi/đến có autocomplete và nút hoán đổi, ngày đi/ngày về bằng date picker `dd/MM/yyyy`, số hành khách và hạng ghế.
- [ ] Validate sân bay đi khác sân bay đến, ngày về không trước ngày đi, số hành khách hợp lệ và ngày không ở quá khứ.
- [ ] Danh sách kết quả hiển thị hãng, logo hợp lệ, giờ bay, thời lượng, điểm dừng, hành lý cơ bản, chính sách hoàn đổi demo và giá cuối; có filter/sort theo giá, giờ và số điểm dừng.
- [ ] Chi tiết chuyến bay dùng timeline trực quan; form hành khách có họ tên, ngày sinh, loại hành khách và giấy tờ demo với validation phù hợp.
- [ ] Có lựa chọn ghế/hành lý ở mức mock khi catalog cung cấp; quote/hold có countdown và tự hết hạn.
- [ ] Kết quả tạo PNR và boarding pass/QR **demo** có watermark `SANDBOX`, không giả là vé khai thác thật.
- [ ] Art direction: bầu trời sáng, route timeline và card trong suốt có kiểm soát; ảnh không chứa chữ hoặc giá.

#### 5B.6. Trải nghiệm 4 - Mua vé xem phim và chọn ghế tương tác

- [ ] Cho chọn thành phố/rạp/phim, poster, ngày dạng chip, định dạng 2D/3D, phụ đề/lồng tiếng và suất chiếu.
- [ ] Màn sơ đồ rạp thể hiện màn chiếu ở phía trên, hàng/cột rõ và hỗ trợ zoom/scroll trên màn nhỏ.
- [ ] Ghế có các trạng thái `AVAILABLE`, `SELECTED`, `OCCUPIED`, `VIP`, `COUPLE`, `ACCESSIBLE`, `HELD`; legend dùng cả icon/pattern/text, không chỉ dựa vào màu.
- [ ] TalkBack đọc được ví dụ `Ghế E7, VIP, còn trống`; touch target tối thiểu 48dp hoặc có vùng chạm tương đương dù hình ghế nhỏ hơn.
- [ ] Backend dùng Firestore transaction giữ ghế atomically trong 5 phút, trả `holdId/expiresAt`; đọc/khóa các ghế theo thứ tự ổn định, giới hạn số ghế mỗi order, có countdown, giải phóng khi hết hạn/hủy và ngăn hai người giữ/mua cùng một ghế. Workers KV không tham gia quyết định ghế trống.
- [ ] Giá cập nhật theo loại ghế/suất; combo bắp nước là P2 và không chặn luồng vé cốt lõi.
- [ ] Receipt tạo vé/QR demo theo từng ghế, tên phim, rạp, phòng, suất và tổng tiền; QR chỉ mở order của đúng owner.
- [ ] Art direction: cinematic dark trong phạm vi feature, poster là điểm nhấn, checkout quay về surface TNBANK sáng/tối chuẩn để tránh trải nghiệm rời rạc.

#### 5B.7. Trải nghiệm 5 - Đặt phòng khách sạn/nhà nghỉ

- [ ] Form có địa điểm autocomplete, check-in/check-out bằng range date picker `dd/MM/yyyy`, số phòng và số khách; validate check-out sau check-in.
- [ ] Kết quả có ảnh, tên, hạng/điểm đánh giá demo, tiện nghi, khoảng cách, giá mỗi đêm và tổng dự kiến; filter theo giá, loại lưu trú, tiện nghi và đánh giá.
- [ ] Detail có gallery, mô tả, tiện nghi, vị trí bản đồ, loại phòng, sức chứa, bữa sáng, chính sách hủy và thuế/phí hiển thị trước checkout.
- [ ] Room availability và giá do backend quote; giữ phòng 10 phút, hết hạn phải kiểm tra lại thay vì tiếp tục bằng giá cũ.
- [ ] Form khách lưu trú và yêu cầu đặc biệt có validation; kết quả tạo voucher/booking code demo với nhãn sandbox.
- [ ] Art direction: editorial ấm, ảnh lớn nhưng gradient/surface bảo đảm chữ đạt tương phản; card phòng tập trung vào tổng giá và điều kiện.

#### 5B.8. Trải nghiệm 6 - Mua sắm

- [ ] Landing có search, category, banner artwork-only, sản phẩm nổi bật; card sản phẩm có ảnh, tên, giá, badge và trạng thái tồn kho mà không nhồi quá nhiều chữ lên ảnh.
- [ ] Product detail có gallery, mô tả, variant, số lượng, tồn kho demo và CTA giỏ hàng; variant bắt buộc phải được chọn trước khi thêm.
- [ ] Giỏ hàng hỗ trợ tăng/giảm/xóa, voucher demo, địa chỉ nhận hàng, phương thức giao và bản tóm tắt tiền hàng/phí/giảm giá/tổng tiền.
- [ ] Backend tạo immutable quote và reserve inventory theo TTL; transaction chống oversell, double checkout và thay giá từ client.
- [ ] Order detail hiển thị timeline `Đã đặt → Đã xác nhận → Đang giao → Hoàn tất` ở mức demo, receipt và tracking code sandbox.
- [ ] Art direction: marketplace sạch, grid ảnh nhất quán, typography thoáng; mọi tên/giá/CTA là Android view, không nhúng vào bitmap.

#### 5B.9. Design system và chất lượng trải nghiệm dùng chung

- [ ] Sáu feature khác nhau về mood nhưng dùng chung token semantic, top app bar, bottom action area, filter chip, date picker, sheet, feedback banner, skeleton, empty/error/offline và receipt component.
- [ ] Có loading skeleton ổn định kích thước, retry theo section, cached catalog có nhãn `Dữ liệu đã lưu` khi offline; không cho checkout bằng quote/availability cũ.
- [ ] Motion 150–300ms, có reduced-motion fallback; không animation làm trì hoãn thanh toán hoặc che trạng thái pending.
- [ ] Hỗ trợ light/dark, màn 320dp/360dp/sw600dp, landscape, font 130%/200%, keyboard/inset và TalkBack focus order.
- [ ] Tương phản WCAG AA, trạng thái không chỉ dùng màu, touch target tối thiểu 48dp, tiền luôn có ký hiệu/đọc đúng locale Việt Nam.
- [ ] Ảnh dùng WebP/AVIF phù hợp, kích thước cố định, cache và placeholder; không tải bitmap quá lớn gây OOM/jank.
- [ ] Lập `asset-manifest` gồm tên asset, nguồn, giấy phép, ngày tải và nơi dùng; không lấy logo/ảnh ngẫu nhiên không rõ quyền sử dụng.
- [ ] PII được mask trong danh sách/receipt/share; screenshot/video demo dùng dữ liệu seed, không dùng số điện thoại/CCCD/thẻ thật.

#### 5B.10. Vòng đời order, giữ chỗ và thanh toán

- [x] Chuẩn hóa state machine trong Worker và tài liệu as-built `docs/EPIC5B_ARCHITECTURE.md`:
  - Happy path: `DRAFT → QUOTED → RESERVED (nếu cần) → PAYMENT_PENDING → PAID → FULFILLED`.
  - Nhánh kết thúc: `FAILED`, `EXPIRED`, `CANCELLED`, `REFUND_PENDING`, `REFUNDED`.
- [x] Chỉ Worker được chuyển state; transition có điều kiện, server timestamp, actor/event và idempotency key; Rules chặn client write.
- [x] Pricing/line-item snapshot do server tạo và bind vào security proof; order/hold hết hạn bị từ chối thay vì tiếp tục bằng giá cũ.
- [x] Một order chỉ có một payment intent đang hoạt động; retry trả lại intent cũ theo `vnp_{orderId}` và không consume proof lần hai.
- [x] Fulfillment chỉ chạy sau trạng thái thanh toán hợp lệ; callback trùng, đến sai thứ tự hoặc app mở lại không được phát vé/nạp tiền/order hai lần.
- [x] Trước khi mở VNPay, Worker gia hạn reservation và toàn bộ resource lock atomically tới payment expiry; nếu hold không còn hợp lệ thì không phát Payment URL.
- [x] Nếu tiền đã được VNPay xác nhận nhưng fulfillment lỗi/không còn tài nguyên hoặc trạng thái provider cho thấy có thể đã trừ/đảo tiền, order chuyển `REFUND_PENDING`/manual review; không hiển thị thành công giả.
- [x] Hủy/thất bại giải phóng ghế, phòng hoặc tồn kho transactionally; availability luôn kiểm tra status + expiry khi giữ tài nguyên, không dựa vào Firestore TTL cleanup.
- [x] Với `Tài khoản TNBANK`: prepare → confirmation → OTP → face nếu high-value → atomic ledger/fulfillment; idempotency và concurrent commit được integration test.
- [x] Với `VNPay Sandbox`: prepare → confirmation → OTP → face nếu high-value → consume proof/tạo payment intent → mở VNPay. Không trừ `bankAccounts.balance`; chỉ fulfill khi IPN/đối soát phía server xác nhận thành công.
- [x] Firestore là authoritative store cho `utilityOrders`, hold/lock, security proof, `paymentIntents`, `paymentEvents` và unique reference; Rules chặn Android ghi trực tiếp, mọi transition đi qua Worker.

#### 5B.11. Tích hợp VNPay Sandbox đúng trust boundary

- [ ] Đăng ký merchant thử nghiệm tại cổng VNPay Sandbox để nhận `vnp_TmnCode` và `vnp_HashSecret`; không ghi credential vào tài liệu, ảnh chụp, APK hoặc Git.
- [x] Cloudflare Worker tạo Payment URL VNPay v2.1.0; Android không tự ký request. Dùng `HMACSHA512`, canonical query được sort/encode đúng đặc tả.
- [x] Dùng Payment URL `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html`; QueryDR URL `https://sandbox.vnpayment.vn/merchant_webapi/api/transaction`; `vnp_Amount = số tiền VND × 100`, `vnp_TxnRef` unique, amount tối thiểu 5.000đ.
- [x] Worker ánh xạ đủ tham số bắt buộc `vnp_Version=2.1.0`, `vnp_Command=pay`, `vnp_TmnCode`, `vnp_Amount`, `vnp_CurrCode=VND`, `vnp_TxnRef`, `vnp_OrderInfo`, `vnp_OrderType`, `vnp_Locale=vn`, `vnp_ReturnUrl`, `vnp_IpAddr`, `vnp_CreateDate` và `vnp_ExpireDate`.
- [x] `vnp_CreateDate/vnp_ExpireDate` format `yyyyMMddHHmmss` theo `Asia/Ho_Chi_Minh`; `vnp_IpAddr` lấy từ `CF-Connecting-IP`; `vnp_OrderInfo` chỉ chứa order ID/nội dung chung.
- [x] Khi ký/xác minh, loại `vnp_SecureHash` và `vnp_SecureHashType`, sort/encode canonical và so chữ ký constant-time; unit test cố định bao phủ canonical/HMAC/QueryDR.
- [x] Android mở URL bằng Custom Tabs sau allowlist chính xác HTTPS + `sandbox.vnpayment.vn` + payment path; không dùng WebView/form thẻ và không log URL đầy đủ. Có unit test chặn HTTP, host giả, user-info và path sai.
- [-] Dùng HTTPS Worker host cho Return/App Link, `android:autoVerify="true"` và `assetlinks.json`; debug/staging đã cấu hình, deploy và được AVD xác minh. Release còn chờ production signing certificate nên chưa được đánh dấu hoàn tất.
- [ ] Luồng server:
  1. App tạo/quote/hold order, hiển thị confirmation và hoàn thành OTP/Smart OTP; nếu high-value thì hoàn thành thêm face proof.
  2. App gửi `orderId + securityProofId + idempotencyKey` tới Worker. Worker xác thực Firebase ID token/owner, hash snapshot, expiry và proof rồi consume proof atomically khi tạo `paymentIntent=PENDING`.
  3. Worker đọc amount/currency/order info từ snapshot phía server, ký Payment URL; app mở Custom Tab.
  4. VNPay chuyển trình duyệt về HTTPS `ReturnUrl`; Worker kiểm chữ ký rồi redirect tới app link/fallback page.
  5. VNPay gọi server-to-server `IPN URL`; Worker kiểm chữ ký và dữ liệu rồi cập nhật transaction/order atomically.
  6. App hiển thị `Đang xác nhận thanh toán` và poll trạng thái server; không coi Return URL là bằng chứng đã trả tiền.
- [x] `ReturnUrl` và `IPN URL` là HTTPS public endpoint không yêu cầu Firebase token; chỉ dữ liệu sau HMAC/đối chiếu được dùng. API tạo intent, status, cancel và reconcile vẫn yêu cầu auth/owner.
- [x] Return handler không nhận order status/amount từ app link; Android chỉ dùng validated HTTPS host/path/order ID để mở order screen rồi gọi status API có auth.
- [x] IPN kiểm HMAC, merchant, txnRef, order/payment, amount `×100` và terminal state; chỉ mã thành công hợp lệ mới fulfill, trạng thái có rủi ro tiền đi manual review.
- [x] IPN trả ACK `RspCode/Message` cho success/not-found/wrong-amount/already-confirmed/bad-checksum; callback terminal idempotent, không fulfill lại.
- [-] Return/IPN độc lập, browser close và process restore đã có server-authoritative reload; result screen poll 4 giây chỉ khi foreground. Còn cần live VNPay evidence cho mọi thứ tự callback, cancel và mất mạng.
- [x] Expiry race phía Worker đi theo state/audit rõ; paid-but-unfulfilled chuyển `REFUND_PENDING`, không suy diễn thất bại chỉ vì UI hết countdown. Emulator integration bao phủ hold expiry/oversell/cancel/reconcile; live VNPay timing vẫn thuộc evidence ngoài code.
- [x] Có QueryDR `POST application/json` phía Worker theo thao tác reconcile có auth; request dùng HMACSHA512 pipe-delimited, response được xác minh HMAC/merchant/txnRef/amount trước transition và không phụ thuộc cron.
- [ ] Refund sandbox là P2: chỉ officer/backend được khởi tạo, có audit và state `REFUND_PENDING/REFUNDED`; không mở API refund trực tiếp cho client.
- [ ] Secrets theo từng environment bằng `wrangler secret`: `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`. Biến không nhạy cảm: `VNPAY_MODE=SANDBOX`, `VNPAY_PAYMENT_URL`, `VNPAY_RETURN_URL`, `VNPAY_IPN_URL`, `VNPAY_QUERY_URL`.
- [ ] Cài secret riêng ở từng Worker environment. Ưu tiên merchant/TmnCode riêng; nếu VNPay chỉ cấp một Sandbox TmnCode/IPN URL, chọn **Staging** làm môi trường tích hợp thật, Development dùng mock/test fixture và Production build đồ án vẫn trỏ sandbox có nhãn rõ qua feature flag. Không giả định một TmnCode có thể cấu hình đồng thời nhiều IPN URL.
- [ ] `VNPAY_MODE`, endpoint và merchant config phải fail-closed khi thiếu/sai; không tự fallback từ sandbox sang production. Public Play build không được trình bày Sandbox như thanh toán tiền thật và phải cập nhật Privacy Policy/Data safety về dữ liệu gửi sang VNPay.
- [ ] API dự kiến:
  - `POST /v1/utility-orders/{orderId}/payments/vnpay`.
  - `GET /v1/payments/vnpay/return`.
  - `GET /v1/payments/vnpay/ipn`.
  - `GET /v1/utility-orders/{orderId}/payment-status`.
  - `POST /v1/utility-orders/{orderId}/cancel` để giải phóng hold hợp lệ.
  - `POST /v1/payments/vnpay/{paymentIntentId}/reconcile` chỉ cho backend/officer được cấp quyền.
- [ ] Nguồn chính thức phải đối chiếu khi code:
  - [VNPay Sandbox - Tích hợp Cổng thanh toán](https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html).
  - [VNPay Sandbox - Đăng ký môi trường thử nghiệm](https://sandbox.vnpayment.vn/apis/docs/gioi-thieu/).
  - [VNPay Sandbox - HMACSHA512 và phiên bản 2.1.0](https://sandbox.vnpayment.vn/apis/docs/chuyen-doi-thuat-toan/changeTypeHash.html).
  - [VNPay Sandbox - FAQ](https://sandbox.vnpayment.vn/apis/docs/faqs/).

#### 5B.12. Dữ liệu và API nghiệp vụ cần bổ sung

- [ ] Catalog/availability: `utilityProviders`, `billInvoices`, `mobileOffers`, `airports`, `flightOffers`, `movies`, `cinemas`, `movieShows`, `movieSeats`, `hotels`, `roomTypes`, `roomAvailability`, `products`, `inventory`.
- [ ] Order/payment: mở rộng `utilityOrders`; tạo `paymentIntents`, `paymentEvents`, `seatHolds`, `bookingHolds`, `inventoryHolds` và unique-reference documents.
- [ ] Tất cả dữ liệu catalog có `status`, `environment`, `updatedAt`; seed ID ổn định để demo/reset, không trộn dữ liệu production giả với sandbox.
- [ ] API search dùng pagination/filter/sort, giới hạn page size; API quote/hold/checkout bắt buộc authentication, ownership và rate limit.
- [x] Data contract tiền dùng `long amountMinor`/safe integer VND; chỉ adapter VNPay nhân 100.
- [x] Event/audit chỉ lưu field đối soát đã sanitize; không lưu HashSecret, dữ liệu thẻ, OTP hoặc raw authorization header.
- [x] Timestamp nghiệp vụ dùng server UTC/Firestore; UI dùng định dạng Việt Nam; adapter VNPay chuyển `yyyyMMddHHmmss` theo `Asia/Ho_Chi_Minh`.
- [x] Firestore Rules deny client write cho order/hold/payment/event/fulfillment/proof; Worker kiểm lại token, owner và role. Rules tests đạt 8/8.
- [ ] Composite index dự kiến theo `ownerId + createdAt`, `ownerId + status + createdAt`, `category + status + updatedAt`; kiểm index thực tế bằng emulator/staging trước khi thêm để tránh index thừa.
- [ ] Retention: payment/order/ledger/audit giữ theo chính sách báo cáo; event payload đã sanitize có thời hạn rõ; hold hết hạn được cleanup nhưng record tối thiểu phục vụ chống replay/audit không bị xóa trước khi đối soát xong.

API domain dự kiến; tên cuối phải khớp conventions Worker hiện có trước khi code:

| Nhóm | Query/lookup | Quote/hold | Order/commit |
|---|---|---|---|
| Hóa đơn | `POST /v1/bills/lookup` | `POST /v1/bills/quote` | Dùng shared utility order |
| Nạp điện thoại | `GET /v1/mobile-offers`, validate recipient | `POST /v1/mobile-topups/quote` | Dùng shared utility order |
| Máy bay | `GET /v1/flights/search`, `GET /v1/flights/{id}` | `POST /v1/flights/holds` | Dùng shared utility order |
| Phim | `GET /v1/movies`, `GET /v1/movie-shows/{id}/seats` | `POST /v1/movie-shows/{id}/holds` | Dùng shared utility order |
| Khách sạn | `GET /v1/hotels/search`, `GET /v1/hotels/{id}` | `POST /v1/rooms/holds` | Dùng shared utility order |
| Mua sắm | `GET /v1/products`, `GET /v1/products/{id}` | `POST /v1/carts/quote`, `POST /v1/inventory/holds` | Dùng shared utility order |
| Shared | `POST /v1/utility-orders`, `GET /v1/utility-orders/{id}` | `POST /v1/utility-orders/{id}/prepare`, challenge theo EPIC 2 | Commit TNBANK hoặc tạo VNPay intent sau security proof |

- [ ] Mọi quote/hold response có `quoteId/holdId`, `version`, `expiresAt`, `pricingSnapshotHash`; request sau phải gửi identifier/version, Worker từ chối stale snapshot bằng lỗi nghiệp vụ có thể retry.
- [x] API cancel kiểm owner/order, idempotent, giải phóng hold và không biến order terminal thành `CANCELLED`; refund/review là transition riêng.
- [ ] Chuẩn hóa error code dùng chung: `VALIDATION_ERROR`, `QUOTE_EXPIRED`, `HOLD_EXPIRED`, `RESOURCE_UNAVAILABLE`, `AUTH_REQUIRED`, `FACE_REQUIRED`, `PAYMENT_PENDING`, `PAYMENT_FAILED`, `ORDER_ALREADY_PAID`, `RATE_LIMITED`; UI map sang thông báo tiếng Việt và CTA phù hợp.

#### 5B.13. Lộ trình triển khai ưu tiên sản phẩm

**Pha 0 - Contract, seed và baseline**

- [ ] Chụp baseline màn Utilities hiện tại; khóa flow map, navigation, state machine, data dictionary và bộ seed cho sáu dịch vụ.
- [ ] Tạo wireframe low-fi + state matrix `loading/empty/error/offline/expired/pending/success` trước khi code visual.
- [ ] Đăng ký merchant VNPay Sandbox, cấu hình HTTPS Return/IPN cho dev và test chữ ký bằng fixture chính thức.
- [ ] Chốt migration tương thích từ `paymentAttempts`, `catalogItems` và `utilityOrders` cũ: script/backfill có dry-run, giữ receipt/history cũ đọc được, không đổi số dư/ledger và có feature flag rollback về Utilities cũ trong lúc triển khai.
- [x] Chốt boundary: Firestore giữ order/payment/hold/lock/proof/ledger; KV không quyết định tiền hay availability; Rules/ownership được kiểm chứng bằng emulator.

**Pha 1 - Hub và shared checkout foundation**

- [x] Xây Utilities Hub 2x3, sáu deep link/destination, shared quote/checkout/payment/result/receipt và route tương thích từ màn generic.
- [x] Tạo Repository/ViewModel/SavedState contract, order state machine, idempotency, hold-expiry và shared component.
- [x] Tái sử dụng proof EPIC 2: confirmation → OTP/Smart OTP → face khi high-value; proof bind snapshot/amount/payment method và consume một lần.

**Pha 2 - Vertical slice hóa đơn + VNPay end-to-end**

- [ ] Hoàn chỉnh tra cứu hóa đơn → quote → checkout → TNBANK/VNPay Sandbox → IPN → receipt.
- [ ] Tích hợp VNPay thật tại Staging trước; test Return/IPN/QueryDR/replay/forged callback và 2FA/high-value trước khi nhân rộng payment sang năm tiện ích còn lại.

**Pha 3 - Nạp điện thoại + rạp phim/ghế**

- [ ] Hoàn chỉnh top-up và state số/nhà mạng/mệnh giá.
- [ ] Hoàn chỉnh browse phim/suất, seat map accessible, atomic seat hold, countdown và vé QR demo.

**Pha 4 - Máy bay + khách sạn**

- [ ] Hoàn chỉnh search/filter/detail/passenger/flight hold và PNR demo.
- [ ] Hoàn chỉnh date range/filter/room detail/room hold/guest/voucher demo.

**Pha 5 - Mua sắm**

- [ ] Hoàn chỉnh catalog/detail/variant/cart/address/shipping/quote/inventory reserve/order timeline.

**Pha 6 - Hardening, visual polish và evidence**

- [ ] Chạy full regression, accessibility/responsive/performance/security matrix; sửa P0/P1 trước khi quay demo.
- [ ] Tạo screenshot light/dark, video sáu luồng và VNPay success/fail/cancel, traceability, asset/license manifest và cập nhật báo cáo sau khi sản phẩm ổn định.
- [ ] Bật Big Update theo remote/local feature flag sau migration smoke; rollback không làm mất order đang pending, hold hoặc receipt lịch sử.

#### 5B.14. Kiểm thử bắt buộc

- [x] Unit: tiền/date/passenger/phone/route/payment URL/seat catalog/order invariant/canonical VNPay/HMACSHA512/status/QueryDR. Android unit và Worker 52/52 đạt ngày 03/12/2026.
- [-] Worker integration: end-to-end ownership, idempotency, ledger và concurrent money/transfer đã đạt 3 lần lặp; quote/seat hold vertical slice đã có. Còn room/stock hold, oversell và atomic fulfillment đầy đủ.
- [ ] VNPay security: đúng/sai signature, sai merchant/amount/txnRef, replay, duplicate IPN, Return trước IPN, IPN trước Return, timeout, cancel, QueryDR reconcile.
- [ ] Expiry race: hold ngắn hơn payment window bị chặn; gia hạn hold thất bại không mở VNPay; IPN success sát/sau expiry không mất tiền và paid-but-unfulfilled đi đúng `REFUND_PENDING/manual review`.
- [x] Security: cả TNBANK/VNPay bị chặn khi proof thiếu/sai/hết hạn/replay; high-value thiếu face bị chặn; binding snapshot/amount/payment method làm proof cũ vô hiệu.
- [x] Accounting: VNPay không debit tài khoản TNBANK; internal payment debit/ledger đúng một lần; idempotency/concurrency regression không double charge.
- [-] Connected test đi đủ sáu destination tới receipt, SavedState/order restore và accessibility; còn manual process-death/offline/session-expiry trên account cloud thật.
- [ ] Movie concurrency: hai user chọn cùng ghế chỉ một hold thắng; hết 5 phút ghế được chọn lại; ghế đôi/accessible có rule và accessibility label đúng.
- [ ] Visual/accessibility: 320dp/360dp/600dp, font 130%/200%, light/dark, TalkBack, keyboard/inset, contrast, touch target và reduced motion.
- [ ] Performance: hub và list không jank/OOM, ảnh có cache/placeholder, seat map thao tác mượt với bộ seed lớn nhất dự kiến.
- [x] Security/privacy: không có VNPay secret trong APK/Git/log; Worker định giá và quyết định status; receipt chỉ hiển thị metadata đã sanitize.
- [x] Rules/authorization: guest/cross-customer/direct writes bị từ chối; App Link và Payment URL được allowlist; public Return không cập nhật state, IPN chỉ cập nhật sau HMAC/reconciliation.
- [ ] Migration/regression: receipt/order cũ vẫn đọc được, backfill chạy lặp không tạo trùng, feature flag rollback an toàn và lịch sử/số dư trước-sau không thay đổi ngoài giao dịch test chủ ý.
- [-] Quota/resilience: transaction contention của nạp/rút và transfer commit dùng bounded exponential backoff + jitter, không retry vô hạn. Còn đo seed/list/polling trong budget Spark/Workers Free và xác minh dừng polling khi terminal/background.

#### 5B.15. Acceptance criteria và Definition of Done

- [ ] Hub hiển thị đúng sáu mục theo đúng tên/thứ tự yêu cầu và mỗi mục mở một giao diện chuyên biệt, không quay lại generic spinner form.
- [ ] Cả sáu luồng demo đi từ đầu tới order/receipt; tối thiểu hóa đơn và vé phim được tự động hóa end-to-end đầy đủ trước khi chấp nhận các catalog còn lại.
- [ ] Receipt phân biệt nguồn thanh toán: TNBANK có source account/balance-after theo quyền; VNPay có provider transaction/reference/bank code đã sanitize và không giả lập biến động số dư TNBANK.
- [ ] Vé phim có sơ đồ ghế tương tác thực tế, nhiều loại/trạng thái ghế, countdown và không double booking.
- [ ] Máy bay, phim, khách sạn và shopping có search/detail/filter/checkout phù hợp domain; không chỉ đổi banner trên cùng một form.
- [ ] VNPay Sandbox chạy đủ success/fail/cancel/pending-reconcile; IPN phía server là nguồn sự thật, callback giả/sai amount không thể tạo order thành công.
- [x] Mọi utility payment qua confirmation + 2FA; từ 10 triệu qua active-liveness/face matching trước debit hoặc phát hành URL VNPay.
- [x] Không có secret VNPay trong APK/Git/log; automated regression không double charge/double fulfillment/oversell hoặc debit khi provider ngoài thất bại.
- [x] Firestore là nguồn sự thật cho order/hold/payment/lock; KV không khóa tài nguyên hoặc quyết định trạng thái tài chính.
- [-] Build, Android unit/lint, Worker 52/52, Rules 8/8, integration 1/1 và connected 10/10 xanh; AVD font 200% đạt, còn manual TalkBack/320dp/360dp/sw600dp/light-dark evidence.
- [ ] Evidence bao phủ đúng rubric: UI đẹp/chuyên nghiệp, Utilities hoạt động ổn định/đầy đủ, Transaction Management có VNPay thật ở Sandbox, database/quan hệ được mô tả và demo video thể hiện đủ sáu tiện ích.
- [-] `plan.md`, verification, kiến trúc/data contract/state machine và test matrix đã cập nhật sau code; còn ERD hình thức, traceability/report tổng và live evidence.
- [ ] Phạm vi ngoài EPIC: kết nối inventory/vé thật, phát hành vé thật, thu thập dữ liệu thẻ, VNPay production và refund production; các nội dung này chỉ ghi hướng phát triển.

#### 5B.16. Coverage gate theo đề bài/rubric và kiểm soát phạm vi

| Nguồn yêu cầu | Bằng chứng EPIC 5B phải tạo | Gate |
|---|---|---|
| PDF Security: mọi transaction qua 2FA; high-value có sinh trắc | Test TNBANK + VNPay thiếu/sai/đúng OTP; order ≥10 triệu qua face; receipt/audit | Không có bằng chứng thì Security chưa đạt |
| PDF Transaction: tích hợp VNPay hoặc Stripe | VNPay Staging Payment URL, Return, IPN, QueryDR, success/fail/cancel/reconcile | Adapter HMAC nội bộ không thay thế gate này |
| PDF Utilities: điện/nước | Lookup cả điện và nước, quote, 2FA, payment, receipt | Cả hai biller bắt buộc |
| PDF Utilities: nạp điện thoại | Chọn nhà mạng/số/mệnh giá, quote, payment, receipt | Bắt buộc |
| PDF Utilities: flight/movie/hotel/e-commerce | Bốn luồng riêng tới receipt; phim có seat map; dữ liệu có nhãn demo | Không được chỉ đổi category trên form chung |
| Technical: dữ liệu nằm trong database/cloud ưu tiên | Catalog, order, hold, payment/event và receipt ở Firestore; Rules/ERD/data dictionary | KV không là nguồn sự thật tiền/hold |
| Rubric UI 1.0: đẹp, chuyên nghiệp | Sáu art direction, shared design system, responsive/accessibility, before/after screenshot | Manual visual QA bắt buộc |
| Rubric Features: ổn định, đầy đủ | Automated + manual happy/edge/concurrency/security tests, không Blocker/Critical | Utilities/Transaction chỉ tự chấm mức 3 sau gate |
| Báo cáo/demo | Traceability, diagram, nguồn VNPay/asset, video đủ sáu luồng | Thực hiện sau Product Done |

Ưu tiên khi thời gian bị giới hạn:

- **Must/P0:** Hub 6 mục; điện + nước; top-up; flight/movie/hotel/shopping luồng riêng; shared checkout; confirmation + 2FA; high-value face; VNPay Return/IPN/QueryDR; Firestore atomic state; receipt/history; security/accessibility cơ bản.
- **Should/P1:** Filter/sort nâng cao, saved/recent/favorite, baggage/seat mock cho flight, hotel map, voucher, shopping tracking, reminder local.
- **Could/P2:** Combo bắp nước, Contacts permission, refund API tự động, animation nâng cao và personalization.
- Không được cắt Must/P0 để đổi lấy nhiều banner/animation; nếu trễ, giảm P2/P1 trước và giữ đầy đủ yêu cầu PDF + security + payment correctness.

### EPIC 6 - Navigation

- [x] Xin location permission có rationale và fallback.
- [-] Hiển thị vị trí hiện tại trên MapLibre: code/build, 6/6 connected tests và native cold-start đạt, không cần key; chờ manual map-screen evidence.
- [x] Nạp branch từ database và hiển thị marker: backend/integration/build đạt; authenticated AVD evidence xác nhận OpenFreeMap vector tiles, tên đường/khu vực TP.HCM và marker hiển thị đồng thời.
- [x] Tính khoảng cách sơ bộ, chọn các ứng viên gần.
- [x] Gọi route API cho walking route.
- [x] Chọn route/branch có đường đi bộ ngắn nhất theo kết quả API.
- [-] Vẽ polyline, hiển thị quãng đường và thời gian dự kiến trên MapLibre: code/build đạt, chờ ghi manual evidence.
- [x] Xử lý location tắt, permission denied, API error và không có branch.

Acceptance:

- Map hiển thị user và nhiều branch.
- Route được yêu cầu ở walking mode.
- Kết quả chọn branch dựa trên route distance, không chỉ khoảng cách đường chim bay.

Kết quả, thuật toán, trust boundary, quyết định bỏ Google Billing và bằng chứng test/deploy: `docs/EPIC6_VERIFICATION.md`.

### EPIC 7 - AI chatbot và deep link

- [x] Chat UI có session, message list, loading, retry.
- [x] Backend AI Provider Router giữ toàn bộ API credential; Android chỉ gọi endpoint của nhóm.
- [x] `GroqProvider` primary dùng model backend `openai/gpt-oss-20b`; fake-adapter test và live provider smoke bằng Worker secret đạt ngày 29/11/2026.
- [x] `CloudflareWorkersAiProvider` fallback dùng `@cf/google/gemma-4-26b-a4b-it`; fake-adapter test và live provider smoke bằng token Workers AI đạt ngày 29/11/2026. Model Llama 3.1 cũ đã bị Cloudflare loại bỏ nên được thay trước deploy.
- [x] Mặc định mọi request gọi Groq trước; chỉ fallback với `429`, `498`, timeout/network, `5xx` hoặc circuit mở.
- [x] Không gọi Groq và Cloudflare song song; test xác nhận Groq success thì Cloudflare có 0 call.
- [x] Tôn trọng `retry-after`; retry Groq tối đa một lần khi thời gian chờ không quá ngưỡng UX, nếu không fallback.
- [x] `400`, `401`, `403`, `404`, `413` và config error không bị coi là quota/fallback im lặng.
- [x] Circuit breaker TTL/reset lưu server-side; hết TTL tự probe Groq.
- [x] Schema chung: `text`, `intent`, `deepLink`, `label`, `provider`, `requestId`, `fallbackReason`.
- [x] Cả hai provider lỗi trả FAQ/rule-based an toàn.
- [x] System prompt giới hạn vai trò, chống instruction override và cấm chatbot cam kết giao dịch.
- [x] Intent schema: `TOP_UP`, `PAY_BILL`, `VIEW_MONTH_TRANSACTIONS`, `TRANSFER`, `FIND_BRANCH`, `HELP`.
- [x] Mở rộng intent/deep link cho toàn bộ nhóm chức năng customer: mở thêm account, profile, settings/theme, security/Smart OTP/eKYC, flight, movie, hotel và shopping; `tnbank://accounts` nay trỏ đúng trang Tài khoản thay vì Dashboard.
- [x] Khi EPIC 5B triển khai, cập nhật chatbot allowlist và intent regression để mở đúng sáu route mới `bills/topup/flights/movies/hotels/shopping`; chatbot chỉ điều hướng, không tạo quote/hold/payment intent hoặc bỏ qua confirmation/2FA.
- [x] Knowledge base điều khoản/sản phẩm TNBANK được chèn server-side vào system prompt và có rule-based fallback: ba loại account, mở bổ sung + OTP/eKYC, Smart OTP/SMS OTP, face verification giao dịch cao, nhóm tiện ích và giới hạn chatbot. AI không tự bịa phí/lãi suất/hạn mức khi backend không cung cấp.
- [x] Response schema có text + optional deep link + label.
- [x] Deep link allowlist mở đúng màn hình; màn hình đích kiểm tra authentication/authorization.
- [x] Truy vấn giao dịch tháng hiện tại bằng backend tool chỉ theo UID hiện tại và chỉ trả aggregate.
- [x] Lọc/redact dữ liệu nhạy cảm trước khi gửi AI.
- [x] Privacy policy nêu rõ Groq/Cloudflare và dữ liệu không được gửi.
- [x] Metric chỉ ghi provider, latency, status, token/usage và fallback reason; không log secret/raw financial prompt.
- [x] Test prompt injection, deep link không hợp lệ và truy cập sai user.
- [x] Test router bằng fake adapters đủ success/rate-limit/timeout/5xx/auth/fallback/both-fail/circuit-reset.

Acceptance:

- Bốn intent bắt buộc trong đề bài có câu demo ổn định.
- Link do chatbot trả về mở đúng màn hình.
- Chatbot không thể bỏ qua OTP/confirmation hay xem transaction của user khác.
- Khi Groq hoạt động và còn quota, response dùng Groq; Cloudflare không bị gọi thừa.
- Khi Groq hết quota/rate limit hoặc tạm thời không khả dụng, cùng request được Cloudflare Workers AI xử lý và UI vẫn nhận đúng schema.
- Sau khi Groq hết thời gian rate-limit/circuit-breaker, request mới tự quay lại Groq mà không cần phát hành lại app.
- Không có `GROQ_API_KEY` hoặc `CLOUDFLARE_API_TOKEN` trong APK, Git history hay client log; Cloudflare Account ID cũng chỉ được giữ trong server-side configuration.

Kết quả, provider policy, privacy/security và bằng chứng test/deploy/live provider: `docs/EPIC7_VERIFICATION.md`.

Nguồn tích hợp chính thức:

- [Groq API compatibility](https://console.groq.com/docs/openai)
- [Groq rate limits và rate-limit headers](https://console.groq.com/docs/rate-limits)
- [Groq API error codes](https://console.groq.com/docs/errors)
- [Cloudflare Workers AI REST API](https://developers.cloudflare.com/workers-ai/get-started/rest-api/)
- [Cloudflare Workers AI model execution](https://developers.cloudflare.com/api/resources/ai/methods/run/)

### EPIC 8 - UI/UX và accessibility

- [x] Design system: màu light/dark, type scale, spacing, radius, button, form, card và dialog bằng resource token.
- [x] Wireframe customer dashboard, officer dashboard và tất cả luồng chính; khớp navigation/code hiện tại.
- [x] Navigation nhất quán, system/native back và nút back cùng pop đúng destination; logout dùng root navigation, predictive back bật.
- [x] Không dùng màu là tín hiệu duy nhất: error/success/offline/status đều có biểu tượng hoặc nhãn chữ.
- [x] Content description/heading/live region/labelFor cho thành phần quan trọng và trạng thái động.
- [x] Touch target tối thiểu 48dp; các cặp màu chữ chính đạt WCAG AA từ 5.74:1 trở lên.
- [x] Responsive bằng scroll/fill viewport, `adjustResize`, bỏ khóa portrait và override `sw600dp`; AVD hierarchy đạt 360x800, 320x568 font 130% và 600x960.
- [x] Chuẩn hóa lỗi form và thông báo nghiệp vụ: field sai vẫn được đánh dấu tại chỗ, đồng thời hiển thị feedback banner có icon, nền/viền semantic, tiêu đề đậm, nội dung hướng dẫn, live region và retry khi phù hợp; áp dụng cho auth, account, transfer, utilities, eKYC/OTP, map/chat và officer.
- [x] Che/mask số dư và số tài khoản mặc định; customer chủ động hiện/ẩn, officer chỉ thấy 4 ký tự cuối trong danh sách.
- [x] Có empty state, accessible loading và offline state toàn cục; CTA được khóa trong lúc xử lý để tránh gửi trùng.

Acceptance/evidence, wireframe, contrast, state matrix và checklist manual trước release: `docs/EPIC8_UI_UX_ACCESSIBILITY.md`.

### EPIC 8B - UI/UX Big Update: premium digital banking

> Trạng thái: **đã triển khai premium vertical slice và đợt visual remediation v2, đang chờ manual hardening/evidence để hoàn tất**. EPIC 8 ở trên là baseline về tính nhất quán, privacy và accessibility; EPIC 8B là đợt nâng cấp lớn về thẩm mỹ, phân cấp thông tin và trải nghiệm sản phẩm. Chỉ các mục có code/build/test hoặc evidence tương ứng mới được đánh dấu `[x]`.

Tài liệu triển khai chi tiết, đặc tả asset và prompt tạo ảnh: [`docs/UI_BIG_UPDATE_PLAN_AND_PROMPTS.md`](docs/UI_BIG_UPDATE_PLAN_AND_PROMPTS.md).

Kết quả code, test, screenshot và backlog còn lại: [`docs/EPIC8B_UI_BIG_UPDATE_VERIFICATION.md`](docs/EPIC8B_UI_BIG_UPDATE_VERIFICATION.md).

#### Mục tiêu và nguyên tắc

- [x] Xây dựng hình ảnh TNBANK nguyên bản, hiện đại và đáng tin cậy; chỉ học hỏi pattern trải nghiệm của ngân hàng dẫn đầu, không sao chép logo, artwork, bố cục nhận diện hoặc trade dress.
- [-] Đã đưa số dư, chuyển tiền, thanh toán và tài khoản lên Home/app shell; còn QR, spending insight và recent transactions khi có model/data thật.
- [x] Các tác vụ chính hiện có đến được trong tối đa 2 lần chạm từ Customer Home; luồng chuyển tiền có tiến trình rõ và không bỏ qua confirmation/OTP.
- [x] Dữ liệu nhạy cảm vẫn che mặc định; hình ảnh không làm yếu security, role, audit hoặc accessibility của EPIC 1-8.
- [x] Dùng Java/XML, Material Components và kiến trúc hiện có; không rewrite sang Compose.
- [x] Dùng nội dung thật từ repository/view model; không hard-code số dư hoặc giao dịch để làm đẹp demo.

#### Thứ tự triển khai ưu tiên sản phẩm

**Pha 0 - Baseline và khóa art direction**

- [-] Đã có native Splash, branded Splash, Login, Customer Home, Profile, Transfer và Map offline screenshot 1080x2400; còn full dark, 360x800 và font 130% cho màn hình authenticated.
- [x] Đã audit UI inventory, component/state/asset và ghi kết quả vào kế hoạch + verification.
- [x] Đã chốt palette, logo direction, typography, icon style, spacing và triển khai Login, Customer Home, Transfer làm màn hình chuẩn.
- [x] Wireframe và asset safe area đã được chốt trước khi tích hợp.

**Pha 1 - Brand foundation và component kit**

- [x] Chuẩn hóa token semantic cho light/dark: primary, secondary, accent, surface, container, text, outline, success, warning và error.
- [-] Đã tạo PNG logo master, adaptive app icon v2 và native splash plate tương phản cao; còn vector hóa, tạo/kiểm tra biến thể đơn sắc, mark ở 24dp/48dp và launcher mask.
- [-] Đã có balance hero, premium/account/banner cards, quick action, section/eyebrow, transaction row, empty/error state và bottom navigation; còn skeleton/status chip/top bar component hóa hoàn toàn.
- [-] Bottom navigation và sáu Customer Home quick action đã dùng hệ vector thống nhất; còn chuẩn hóa icon cho toàn bộ form/supporting flow.
- [x] Đã tạo, tối ưu và tích hợp WebP production không chứa chữ vào Splash, Login, Home, Account, Utilities và Chat; Login crop/light đã có emulator evidence.

**Pha 2 - Demo impact: App shell, Login và Customer Home**

- [x] Native Android Splash và in-app Splash dùng cùng brand background/mark tương phản cao, giữ session routing và không còn màn hình trắng/logo chìm; in-app Splash có entrance animation và thời gian hiển thị tối thiểu 1,8 giây ở mỗi lần cold launch để nhận diện thương hiệu không bị lướt qua khi khôi phục session nhanh.
- [x] Login dùng gradient brand riêng, logo nằm trên white/gold plate nên không hòa vào nền; trust/security cues, password visibility, recover flow, lỗi/loading và edge-to-edge đúng system bar.
- [x] App shell xử lý inset theo destination và bottom navigation 5 mục thật: Tổng quan, Tài khoản, Thanh toán, Trợ lý, Cá nhân; thanh cao 80dp, icon 24dp và dùng item padding mặc định Material để không cắt nhãn hay chiếm quá nhiều vùng nội dung.
- [x] Profile có mục `Cài đặt` ngay bên dưới chỉnh sửa hồ sơ, chứa bộ chọn nền ứng dụng lưu bằng SharedPreferences với ba theme `Sáng tối giản`, `Aurora xanh ngọc`, `Sen vàng thanh lịch`; Activity áp dụng nền chung, các màn nội dung dùng nền trong suốt và card/surface đặc để giữ tương phản. Prompt tạo WebP production được lưu tại `docs/APP_BACKGROUND_IMAGE_PROMPTS.md`.
- [-] Customer Home có greeting, balance hero che mặc định, mã khách hàng/eKYC tách thành hai identity card và status backend được Việt hóa, sáu quick-action card có icon và ba account card premium theo từng loại. `CHECKING/SAVING/MORTGAGE` chỉ giữ trong data contract; UI hiển thị `Tài khoản thanh toán/Tài khoản tiết kiệm/Khoản vay thế chấp`, status tiếng Việt, màu/icon/nội dung riêng và không cộng Mortgage vào tổng tài sản. Còn avatar/notification, carousel, spending insight và recent transactions khi bổ sung data contract.
- [x] Banner dùng artwork không chữ; title/body/CTA được dựng bằng Android view.
- [-] Home giữ loading/empty/error/offline và layout ổn định; còn pull-to-refresh và skeleton.

**Pha 3 - Money flows và account experience**

- [x] Account List là destination riêng; Account Detail có hero và section riêng cho checking, saving, mortgage cùng CTA phù hợp.
- [-] Transaction history có filter và premium rows; còn filter chip, group theo ngày và share receipt an toàn.
- [x] Transfer trình bày theo 5 bước: người nhận → số tiền/nội dung → Smart OTP/SMS OTP → quét khuôn mặt khi từ 10 triệu → receipt. OTP và face là hai card/màn riêng, không còn hiển thị chồng trong cùng form.
- [-] Đã giữ account mask, validation, beneficiary và ngân hàng nhận; còn money formatter trực tiếp, hiển thị phí và status chip chuyên biệt.
- [-] Receipt giữ reference/time/status bằng text; còn icon trạng thái, chuẩn hóa toàn bộ timestamp `dd/MM/yyyy HH:mm` và CTA share.

**Pha 4 - Utilities, eKYC/security, Map và AI assistant**

- [-] Utilities có banner artwork-only 148dp, phần mô tả tách khỏi ảnh nên không còn chữ chồng lên icon; nhóm dịch vụ, source/quote/OTP/receipt/history rõ; còn favorites/recent/search catalog.
- [ ] Thực hiện toàn bộ `EPIC 5B`: Utilities Hub 6 mục, sáu giao diện domain-specific, shared checkout/receipt, giữ chỗ an toàn và VNPay Sandbox; EPIC 8B chịu trách nhiệm visual/accessibility, EPIC 5B chịu trách nhiệm nghiệp vụ/payment/security.
- [x] Officer Create Customer có eKYC bắt buộc gồm hai preview CCCD và đăng ký active-liveness; Transfer có OTP và face matching ở hai bước riêng với status/error state dễ quét.
- [-] MapLibre có premium header/full-height card, OpenFreeMap vector primary → CARTO raster fallback, timeout/retry riêng, camera theo tọa độ thật do thiết bị cung cấp và chỉ dùng tham chiếu TP.HCM khi không lấy được location; nếu ngoài bán kính 120 km thì giữ nguyên vị trí, thông báo ngoài khu vực và khóa route thay vì âm thầm thay tọa độ. Offline branch seed và route ước tính vẫn có; marker người dùng dạng tâm tròn navy/teal, marker chi nhánh dạng ghim vàng có biểu tượng ngân hàng, kèm chú giải trên bản đồ; còn bottom sheet chi tiết chi nhánh và manual evidence cho bộ marker/location mới.
- [x] Chat dùng assistant avatar, suggestion chips có hành động, nhãn `Bạn`/`TNBANK Assistant` tách khỏi bubble, bubble rõ vai trò, không hiển thị provider nội bộ và không tạo CTA khi deep-link/label là `null`; vẫn giữ loading/error và deep-link card hợp lệ.
- [x] Profile đã có branded identity hero, avatar initials, identity/contact cards và nút đăng xuất kèm hộp thoại xác nhận; logout của customer đã được gỡ khỏi Dashboard và gom đúng vào Profile. Security đã chia step card; session-management UI nâng cao là phần polish tùy chọn.

**Pha 5 - Officer workspace**

- [-] Officer Home có branded workspace/banner riêng và lưới 4 nghiệp vụ có icon: Tạo khách hàng, Tìm &amp; quản lý, Duyệt eKYC, Lãi suất tiết kiệm. Hai form lớn ẩn mặc định và chỉ mở theo lựa chọn; còn KPI card/action queue từ dữ liệu backend.
- [-] Customer search/result giữ che dữ liệu, error/loading và management action; còn list/filter/status chip.
- [ ] Tách form tạo/sửa customer thành wizard theo nhóm thông tin; ngày sinh dùng date picker và hiển thị `dd/MM/yyyy`.
- [-] KYC review, account/rate management đã dùng premium section và touch target; audit log UI vẫn chờ data contract.

**Pha 6 - Polish, kiểm thử và evidence**

- [ ] Motion 150-300ms, có mục đích, không chặn thao tác; tôn trọng animator scale/reduced motion và không animate số dư nhạy cảm.
- [-] Automated hierarchy/connected test đã đạt trên resizable AVD; còn manual 320dp, 360dp, 600dp, landscape/multi-window và font 130%/200% cho UI mới.
- [-] Semantic labels/live region/touch target baseline được giữ và lint đạt; còn manual TalkBack focus/Scanner matrix trên UI mới.
- [-] Native Splash/in-app Splash/Login/Home/Profile/Transfer/Map offline đã kiểm tra trực quan trên emulator, APK build đạt; còn full matrix và thiết bị thật.
- [x] Android unit, lint, assemble và 6/6 connected tests đều xanh sau UI Big Update.
- [-] Đã có Login/Splash golden screenshot không PII và authenticated Home/Profile/Transfer/Map light evidence; còn dark screenshot/video và officer evidence.

#### Definition of Done của UI Big Update

- [ ] Login, Customer Home, Transfer, Account detail, Utilities, Chat và Officer Home có visual hierarchy nhất quán và đủ state.
- [ ] Không còn component quan trọng dùng style/margin/color hard-code ngoài design token hoặc component kit đã chốt.
- [x] Không có chữ lỗi do AI, watermark, logo ngân hàng khác hoặc chữ/CTA nhúng trong artwork.
- [x] Tất cả CTA thật là Android view; artwork trang trí dùng `importantForAccessibility="no"` và nội dung có nghĩa có mô tả.
- [x] Unit/lint/6 connected tests xác nhận không regression client; authentication/authorization/OTP/transaction contract không bị sửa.
- [ ] Build/unit/lint/connected tests xanh; manual checklist 4 kích thước/font, light/dark và TalkBack có evidence.
- [ ] Có before/after screenshot, asset manifest, license/source log và video demo cho báo cáo/bảo vệ.

## 10. Danh sách màn hình

### Guest/Auth

- Splash/session routing.
- Login.
- Forgot/recover credentials.
- Initial credential change/activation.

### Customer

- Customer home/dashboard.
- Profile/view-edit.
- eKYC consent, capture, review, status.
- Account list.
- Checking detail.
- Saving detail.
- Mortgage detail.
- Transaction history/filter/detail/receipt.
- Deposit.
- Withdraw.
- Internal transfer.
- Interbank transfer.
- Beneficiary list/edit.
- Transaction confirmation.
- OTP verification.
- High-value verification.
- Utilities Hub 2x3: hóa đơn, nạp điện thoại, máy bay, phim, khách sạn/nhà nghỉ, mua sắm.
- Bill provider/list, bill lookup/detail và bill checkout.
- Mobile carrier/recipient, denomination/offer và top-up checkout.
- Flight search/result/filter/detail, passenger/seat/baggage, hold và PNR sandbox.
- Movie/cinema/showtime, interactive seat map, seat hold và ticket QR sandbox.
- Hotel search/filter/detail, room selection/hold, guest form và voucher sandbox.
- Shopping home/search, product detail/variant, cart/address/shipping và order tracking sandbox.
- Shared utility checkout, payment method, VNPay pending, payment result, receipt và order detail.
- Branch map/route.
- Chat list/session.
- Settings/security/logout.

### Officer

- Officer dashboard.
- Customer search/list/detail.
- Create customer.
- Edit customer.
- KYC review queue/detail.
- Account creation/detail cho checking, saving và mortgage.
- Savings rate list/create effective rate.
- Branch/catalog management nếu triển khai.
- Audit log view theo quyền.

## 11. Phân tích và thiết kế cần tạo

### 11.1. Tài liệu yêu cầu

- [ ] Vision/scope 1-2 trang.
- [ ] Actor list và role definition.
- [ ] Functional requirements có mã `FR-xxx`.
- [ ] Non-functional requirements có mã `NFR-xxx`.
- [ ] Business rules có mã `BR-xxx`.
- [ ] Use-case catalog.
- [ ] Acceptance criteria cho từng use case.
- [ ] Traceability matrix.

### 11.2. Diagram bắt buộc/đề xuất

- [ ] System context diagram.
- [ ] Use case diagram tổng thể.
- [ ] Use case diagram cho customer.
- [ ] Use case diagram cho officer.
- [ ] Component/solution architecture diagram.
- [ ] Deployment/infrastructure diagram.
- [ ] Class diagram cho model/domain/repository quan trọng.
- [ ] ERD/logical database diagram.
- [ ] Sequence: login/session.
- [ ] Sequence: Officer tạo customer + CCCD + face enrollment + consume phiên eKYC.
- [ ] Sequence: transfer + OTP proof + face matching + atomic ledger.
- [ ] Sequence: utility quote/hold → confirmation → OTP/Smart OTP → face nếu high-value → TNBANK commit hoặc VNPay Payment URL.
- [ ] Sequence: VNPay Return + IPN + QueryDR reconciliation, gồm callback trùng/sai thứ tự.
- [ ] Sequence: hai user giữ cùng ghế/phòng/tồn kho và transaction giải quyết cạnh tranh.
- [ ] Sequence: chatbot intent -> deep link.
- [ ] Activity/state diagram cho transaction lifecycle.
- [ ] State diagram riêng cho utility order/hold/payment/fulfillment/refund.

### 11.3. Tiêu chí chất lượng diagram

- [ ] Tên class/entity/field khớp code và database.
- [ ] Cardinality và quan hệ rõ.
- [ ] Không vẽ tất cả SDK class gây rối; tập trung class nhóm sở hữu.
- [ ] Mũi tên, layer và boundary nhất quán.
- [ ] Mỗi diagram có chú thích, phạm vi và phiên bản/ngày cập nhật.
- [ ] Diagram được cập nhật sau khi code thay đổi quan trọng.

## 12. Kế hoạch kiểm thử

### 12.1. Unit test

- [x] Money validation và format.
- [x] Savings monthly profit.
- [x] Mortgage monthly/biweekly schedule display logic.
- [x] Transfer limits và available balance (`transaction-management.test.js`, emulator concurrency/balance assertions).
- [x] Transaction state transition (`PENDING/COMPLETED/FAILED/REVERSED`) và invalid-state rejection.
- [ ] Utility order state transition (`DRAFT/QUOTED/RESERVED/PAYMENT_PENDING/PAID/FULFILLED/FAILED/EXPIRED/CANCELLED/REFUND_PENDING/REFUNDED`) và invalid-state rejection.
- [ ] VNPay canonicalization/HMACSHA512, amount ×100, timezone GMT+7, ACK/status mapping và proof binding.
- [x] Idempotency behavior cho deposit/withdraw và savings policy.
- [x] OTP expiry/attempt/cooldown/replay (`security.test.js` + emulator integration).
- [x] Role/permission mapping (`UserSessionTest`, Rules tests và navigation guard tests).
- [x] Chat intent/deep-link mapping (`ai-chat.test.js`).
- [x] AI Provider Router: Groq success, quota/rate-limit fallback sang Cloudflare, circuit breaker và khôi phục Groq sau reset bằng fake adapters.
- [x] Nearest-route selection: Haversine shortlist và quyết định cuối theo walking distance.

### 12.2. Integration test

- [x] Auth -> role -> dashboard bằng Android connected tests + Firebase/Worker emulator flow.
- [x] Officer create customer -> customer login bằng emulator integration và live cloud officer smoke.
- [x] Officer upload hai mặt CCCD + đăng ký face template -> tạo customer/eKYC `APPROVED` -> consume phiên onboarding bằng emulator integration.
- [x] Transfer -> OTP -> ledger -> history -> receipt, gồm commit concurrent/idempotent.
- [x] Adapter payment sandbox nội bộ: initiation -> signed callback -> order result, gồm fake signature/replay/reversal.
- [ ] VNPay Sandbox v2.1.0: Worker-signed Payment URL → Custom Tab → Return/IPN → server-authoritative status → QueryDR reconciliation; kiểm duplicate/out-of-order callback và không double fulfillment.
- [ ] Concurrent seat/room/inventory hold: chỉ một user thắng, TTL hết hạn giải phóng được và client không thể sửa giá/availability.
- [x] Firestore Security Rules đạt emulator và cloud anonymous-deny `403` 3/3; KV private-access/API authorization đạt guest/cross-customer integration. Authenticated UI cloud evidence được theo dõi riêng ở manual regression.
- [x] Account detail/deposit/withdraw/history/savings policy đạt Worker integration, concurrency và ledger assertions; Rules/Indexes đã deploy 3/3. Authenticated UI cloud evidence được theo dõi riêng ở manual regression.
- [x] Chat backend -> controlled monthly aggregate tool -> server allowlisted deep link bằng emulator integration.
- [x] Groq primary -> Cloudflare Workers AI fallback -> normalized response: fake-adapter integration và live provider routing đều đạt.

### 12.3. UI/end-to-end test

- [ ] Happy path cho 7 nhóm feature.
- [ ] Validation field trống/sai format/số tiền biên.
- [ ] Rotate/background/restore state nếu app hỗ trợ.
- [ ] Mất mạng, mạng chậm, timeout, retry.
- [ ] Permission denied cho camera/location.
- [ ] Session hết hạn giữa quy trình.
- [ ] Double tap submit.
- [ ] Sáu luồng Utilities 5B, đặc biệt movie seat map, expired quote/hold, VNPay success/fail/cancel/pending và restore sau process death.
- [ ] Deep link khi chưa login và khi sai role.
- [ ] Thiết bị màn hình nhỏ và font scale lớn.

### 12.4. Security test

- [-] Không có API key bí mật trong APK/repository: `.gitignore` và pre-push scan đạt; cần scan lại commit/Git history và release APK/AAB sau initial push.
- [-] Không log password, OTP, token, face image URL hay dữ liệu thẻ: logger/repository review đạt; cần logcat/release evidence trên thiết bị thật.
- [x] User A không truy cập user B trong Rules, Worker eKYC/chat/account integration tests.
- [x] Customer không tự gán officer role; Rules từ chối role mutation và Worker xác minh claim + user document.
- [x] Balance không ghi trực tiếp từ client; Rules deny và mọi mutation đi qua Worker transaction.
- [x] OTP brute-force/rate-limit/expiry/cooldown/replay được unit + emulator integration kiểm tra.
- [x] Replay payment callback/transaction request bị chặn bằng event/idempotency key.
- [x] Tamper amount sau confirmation bị chặn vì commit dùng server-side intent/order đã chuẩn bị.
- [x] Prompt injection không vượt authorization/deep-link allowlist và không truy cập dữ liệu user khác.
- [ ] Screenshot protection cho màn hình cực kỳ nhạy cảm nếu áp dụng.

### 12.5. Performance/reliability

- [x] Danh sách transaction phân trang tối đa 20 mục, cursor/index; không tải toàn bộ.
- [-] Ảnh eKYC được nén JPEG và giới hạn khoảng 2 MB trước upload; chờ đánh giá chất lượng ảnh trên thiết bị thật.
- [x] Network/Firebase/Worker call bất đồng bộ, callback được đưa về main thread; không thực hiện HTTP trực tiếp trên main thread.
- [ ] Theo dõi crash/ANR trong internal test.
- [ ] Kiểm tra 100+ giao dịch seed và nhiều phiên chat.
- [ ] Kiểm tra backend retry và dữ liệu nhất quán khi lỗi giữa chừng.

### 12.6. Test evidence

Mỗi test case quan trọng lưu:

- Test case ID.
- Requirement ID.
- Preconditions.
- Steps.
- Expected/actual result.
- Device/build.
- Screenshot/video/log đã redact.
- Người test và ngày test.
- Trạng thái bug liên quan.

## 13. Kế hoạch 8 tuần

> Nếu deadline khác 8 tuần, giữ nguyên thứ tự sản phẩm trước, hồ sơ sau và nén/giãn thời lượng; không cắt các cổng bảo mật P0.

### Tuần 1 - Khởi tạo sản phẩm và vertical slice đầu tiên

- [-] Đã đọc/phân tích đề và rubric; còn xác nhận với giảng viên về sandbox payment/OTP/eKYC và mẫu báo cáo.
- [x] Chốt TNBANK, `com.tnbank.mobile`, branding và Java/XML + Firebase Spark + Cloudflare Worker stack.
- [x] Android/Firebase/Worker/CI workflow, initial push, Actions secret, clean-clone verification và CI nhánh `main` đã đạt.
- [x] App mobile mới cấu hình `compileSdk/targetSdk 36`, đúng yêu cầu Google Play tại ngày 29/11/2026.
- [ ] Tạo app record trong Play Console, xác minh loại/ngày tạo developer account và hoàn thành các bước identity verification có thể làm sớm.
- [ ] Nếu thuộc diện testing bắt buộc, tuyển tối thiểu 12 tester dự phòng thêm 2-3 người và chuẩn bị danh sách opt-in.
- [-] Data contract/auth-role rules đã có trong code/docs; còn permission matrix chi tiết từng collection/API.
- [x] Splash -> login -> role routing -> customer/officer dashboard -> profile view đã build/test.
- [ ] Seed hai tài khoản test và thiết lập reset demo.
- [x] Demo gate: hai role/cloud smoke, Android routing, clean clone và CI xanh.

### Tuần 2 - User profiles và account management

- [x] Hoàn thiện auth/session/recovery và Security Rules theo role/ownership; email delivery thật còn ở manual evidence.
- [x] Officer tạo/sửa customer, thông tin đăng nhập và ba loại tài khoản ngân hàng.
- [x] Customer xem/sửa profile trong phạm vi allowlist.
- [x] Account list và ba view checking/saving/mortgage.
- [-] Savings rate/profit, mortgage monthly/biweekly amount và transaction history đã hoàn thiện local; chờ cloud UI evidence.
- [x] Unit/Rules/emulator integration/connected tests cho role, profile và account view.
- [ ] Phát hành closed-test build đầu tiên chậm nhất cuối tuần 2; xác minh ít nhất 12 tester đã opt-in và duy trì liên tục trong 14 ngày nếu tài khoản bị áp dụng quy định này.
- [ ] Demo gate: officer tạo customer + Checking bắt buộc + các account tùy chọn khách yêu cầu; customer đăng nhập và chỉ xem đúng các loại account đã mở.

### Tuần 3 - Security, eKYC, 2FA và giao dịch cốt lõi

- [x] Camera/upload/review/status eKYC đã có code + emulator integration; còn device/cloud recording.
- [x] High-value face proof hoạt động trên AVD và thiết bị bất kể có Class 3 hay không; giữ owner/transfer/OTP binding, TTL và one-time consumption. Báo cáo phải ghi rõ đây là app-level face matching cho demo, không phải hardware-backed Face ID.
- [x] OTP challenge, expiry, attempt limit, cooldown, replay protection và confirmation.
- [x] Deposit/withdraw, internal transfer và interbank transfer.
- [x] Atomic balance, double-entry ledger, idempotency và receipt/history.
- [ ] Demo gate: eKYC end-to-end; OTP sai không ghi giao dịch; giao dịch cao có face verification; ledger cân bằng.

### Tuần 4 - Payment và utilities

- [x] Adapter payment sandbox nội bộ: initiation, HMAC signed callback/webhook, idempotency và reconciliation; đây chỉ là baseline kỹ thuật, chưa phải tích hợp nhà cung cấp thực tế.
- [ ] VNPay Sandbox v2.1.0 thật được theo dõi ở Tuần 4B/EPIC 5B và chỉ hoàn tất khi Staging có Return/IPN/QueryDR evidence.
- [x] Thanh toán điện/nước và nạp tiền điện thoại.
- [x] Flight/movie/hotel/e-commerce catalog và order flow.
- [x] Toàn bộ utility transaction qua confirmation + 2FA trước persistence.
- [x] Reversal/error handling và lịch sử/receipt.
- [ ] Demo gate: bill payment và ít nhất một order cho mỗi nhóm catalog truy cập được; một order chạy end-to-end.

### Tuần 4B - Utilities & Payments Big Update (kế hoạch mới)

- [ ] Pha 0–1: khóa contract/state machine/seed/migration/feature flag, Firestore/KV boundary, xây Utilities Hub 2x3 và shared checkout/payment/result/receipt.
- [ ] Pha 2: hoàn tất hóa đơn + VNPay Sandbox end-to-end, IPN làm nguồn sự thật và reconciliation.
- [ ] Pha 3: hoàn tất nạp điện thoại và phim/rạp/suất/sơ đồ ghế có atomic hold.
- [ ] Pha 4: hoàn tất máy bay và khách sạn/nhà nghỉ với search/filter/detail/hold.
- [ ] Pha 5: hoàn tất shopping catalog/detail/cart/address/inventory hold/order timeline.
- [ ] Pha 6: regression, accessibility, responsive, security, performance và evidence; chi tiết/DoD theo EPIC 5B.
- [ ] Demo gate: đủ sáu giao diện riêng, sáu receipt demo, mọi payment qua 2FA, high-value qua face, movie seat không double booking và VNPay success/fail/cancel/pending-reconcile chạy đúng.

### Tuần 5 - Navigation, chatbot và hoàn tất phạm vi chức năng

- [-] MapLibre online tiles + nearby branch markers đã có authenticated AVD evidence, không cần key; current-location thực trong vùng phục vụ và walking polyline vẫn chờ device evidence.
- [x] Walking route và chọn branch theo quãng đường đi bộ ngắn nhất; adapter/unit/live route smoke đạt.
- [x] Chat UI, backend proxy, controlled intent/tool và rule-based safety fallback.
- [x] Groq primary + Cloudflare Workers AI fallback router/circuit/metric đã test fake adapter; hai live provider, circuit-open fallback và deploy 3/3 đạt.
- [x] Deep links cho top-up, bills, monthly transactions, transfer và branch.
- [-] Bảy nhóm business requirements đều có implementation; chờ manual end-to-end evidence và self-assessment cuối.
- [ ] Khi đủ 14 ngày/12 tester, nộp đơn xin production access ngay; lưu bằng chứng tester, feedback và các lỗi đã sửa.
- [ ] Demo gate: tất cả bảy nhóm tính năng có luồng chạy được trên app.

### Tuần 6 - Product hardening, UI polish và release candidate

- [x] UI polish, accessibility, privacy masking, loading/error/empty/offline states và responsive resources.
- [-] Automated regression, Rules và concurrency/idempotency đạt; còn performance seed, TalkBack và thiết bị thật.
- [ ] Sửa toàn bộ Blocker/Critical và các Major ảnh hưởng demo.
- [ ] Tạo signed release candidate AAB và đưa lên internal testing.
- [ ] Chốt feature freeze; từ đây chỉ sửa lỗi hoặc thiếu requirement.
- [ ] Product gate: app đạt Product Definition of Done cho toàn bộ bảy nhóm chức năng.

### Tuần 7 - Phát hành sản phẩm và hoàn thiện phân tích/thiết kế

- [ ] Hoàn thiện Play listing, privacy policy, Data safety và nộp production/public release sớm.
- [ ] Trích xuất yêu cầu, class, entity, component và luồng từ implementation cuối.
- [ ] Hoàn thiện use cases, class diagrams, ERD, component và deployment diagrams khớp code.
- [ ] Viết phần architecture, lý do chọn công nghệ, principles/patterns/practices.
- [ ] Lập traceability matrix và chọn screenshot/test evidence.
- [ ] Bắt đầu báo cáo theo mẫu Khoa sau khi diagram đã khớp sản phẩm.
- [ ] Documentation gate: Architecture và Analysis & Design đạt mức 3 của rubric.

### Tuần 8 - Báo cáo, video, public release và bảo vệ

- [ ] Regression toàn bộ rubric.
- [ ] Kiểm thử trên thiết bị thật.
- [ ] Chốt report, reference, mục lục, chính tả.
- [ ] Quay/chỉnh video demo.
- [ ] Theo dõi Play review, xử lý lỗi chính sách và xác minh public production listing.
- [ ] Chuẩn bị slide/kịch bản demo/Q&A/fallback APK.
- [ ] Submission gate: app tải/cài được từ Google Play production listing công khai; toàn bộ deliverable mở được.

## 14. Phân công nhóm

### Phương án 3 thành viên

| Thành viên | Sở hữu chính | Sở hữu phụ |
|---|---|---|
| TV1 - App/Architecture | Project foundation, MVVM, auth, profiles, account UI, integration | CI, release, code review |
| TV2 - Backend/Security | Data model, Cloudflare Worker/KV, rules, OTP, ledger, payment, eKYC | Security tests, infrastructure diagrams |
| TV3 - Feature/UI/QA | Utilities, Maps, chatbot, design system, UI test | Report, video, traceability |

### Phương án 2 thành viên

| Thành viên | Sở hữu chính | Sở hữu phụ |
|---|---|---|
| TV1 | Android architecture/UI, auth, profiles, accounts, maps, release | Report UI, code review backend |
| TV2 | Firebase/backend, security, transactions, payment, utilities, chatbot | Testing, diagrams, code review app |

Quy tắc phối hợp:

- [ ] Mỗi module có một owner và ít nhất một reviewer.
- [ ] Không để một người duy nhất biết cách release, seed demo hoặc vận hành backend.
- [ ] Mỗi ngày cập nhật board; mỗi tuần demo increment.
- [ ] Pair programming cho OTP/ledger/payment/security rules.
- [ ] Tuần 1-6 chỉ thu thập screenshot, test evidence và decision log; viết báo cáo chính sau product feature freeze để không làm chậm sản phẩm và tránh tài liệu lệch code.

## 15. Git, CI/CD và quản lý công việc

### Git workflow

- `main`: luôn build được, chỉ nhận PR.
- `develop` nếu nhóm cần nhánh tích hợp; nếu nhóm nhỏ có thể trunk-based với PR ngắn.
- Nhánh: `feature/<id>-<name>`, `fix/<id>-<name>`, `docs/<name>`.
- Commit ngắn, có ý nghĩa, gắn issue ID.

PR checklist:

- [ ] Scope nhỏ và mô tả rõ.
- [ ] Có screenshot/video nếu đổi UI.
- [ ] Có test hoặc lý do chưa thể test.
- [ ] Không chứa secret/file local.
- [ ] CI xanh.
- [ ] Reviewer đã kiểm tra acceptance criteria.
- [ ] Diagram/report cập nhật nếu kiến trúc/nghiệp vụ đổi.

Board columns:

`Backlog -> Ready -> In Progress -> Review -> QA -> Done`

Severity bug:

- Blocker: không build/cài/đăng nhập/demo được.
- Critical: sai số dư, bypass auth/OTP, mất dữ liệu, crash luồng P0.
- Major: chức năng chính lỗi nhưng có workaround.
- Minor: lỗi hiển thị/UX không chặn demo.

Release không được phép còn Blocker/Critical; Major phải có quyết định và kế hoạch rõ.

## 16. Báo cáo dự án

### Cấu trúc đề xuất

1. Bìa theo mẫu Khoa.
2. Lời cảm ơn nếu mẫu yêu cầu.
3. Nhận xét/phân công thành viên nếu mẫu yêu cầu.
4. Mục lục, danh mục hình, danh mục bảng.
5. Giới thiệu bài toán, mục tiêu, phạm vi.
6. Phân tích yêu cầu và use cases.
7. Kiến trúc và lý do chọn công nghệ.
8. Nguyên lý/pattern/practice: MVVM, Repository, separation of concerns, least privilege, idempotency, auditability.
9. Thiết kế UI và design system.
10. Class diagrams.
11. Database design, ERD, data dictionary, security rules.
12. Component/deployment/infrastructure diagrams.
13. Implementation: cấu trúc code, module, luồng quan trọng.
14. Mô tả đầy đủ 7 nhóm tính năng bằng screenshot và luồng.
15. Kiểm thử: chiến lược, test case, kết quả, bug đã sửa.
16. Triển khai Google Play và hướng dẫn cài đặt.
17. Hạn chế, bảo mật/quyền riêng tư và hướng phát triển.
18. Kết luận.
19. Tài liệu tham khảo.
20. Phụ lục: test accounts, demo data, traceability, link source/video/store.

Checklist rubric báo cáo:

- [ ] Đúng mẫu Khoa.
- [ ] Mục lục tự động và số trang đúng.
- [ ] Caption/đánh số hình bảng nhất quán.
- [ ] Không lỗi chính tả/ngữ pháp đáng kể.
- [ ] Tài liệu tham khảo đầy đủ và thống nhất kiểu trích dẫn.
- [ ] Không chèn secret, OTP thật, token hay PII thật.
- [ ] Screenshot rõ, không cắt nội dung quan trọng.
- [ ] Mỗi yêu cầu trong PDF có ít nhất một vị trí trong báo cáo.
- [ ] Diagram khớp implementation cuối.
- [ ] Phân công và đóng góp thành viên minh bạch.

## 17. Video demo và buổi bảo vệ

### Kịch bản video đề xuất

1. Title, thành viên, tên app.
2. Sơ đồ kiến trúc cực ngắn.
3. Login customer/officer và phân quyền.
4. Officer tạo customer và review eKYC.
5. Customer xem ba loại account.
6. Saving rate/profit và mortgage schedule.
7. Deposit/withdraw/history.
8. Internal/interbank transfer, confirmation, OTP, receipt.
9. High-value verification.
10. Utilities Hub sáu mục, chọn ghế phim và VNPay Sandbox qua 2FA → Custom Tab → pending/IPN → receipt; có một nhánh fail/cancel ngắn để chứng minh không trừ/fulfill sai.
11. Map, nearby branches, walking route ngắn nhất.
12. Chatbot hỏi đáp và deep links.
13. Play Store/internal track install và kết luận.

Checklist quay:

- [ ] Seed data trước khi quay.
- [ ] Tắt notification cá nhân và che PII.
- [ ] Quay 1080p, chữ dễ đọc, không rung/giật.
- [ ] Không cắt bỏ bước OTP/confirmation làm mất bằng chứng.
- [ ] Có phụ đề/chú thích khi backend sandbox được dùng.
- [ ] Video không phụ thuộc mạng không ổn định nếu có thể chuẩn bị fallback.
- [ ] Kiểm tra link video và quyền xem bằng tài khoản khác.

Checklist bảo vệ trực tiếp:

- [ ] APK/AAB, source, report, slide, video có ít nhất hai bản sao.
- [ ] Có hai test account: customer và officer.
- [ ] Có OTP/test mechanism hợp lệ cho demo.
- [ ] Có seed/reset demo nhanh.
- [ ] Có kế hoạch fallback khi payment/AI/maps ngoài hệ thống lỗi.
- [ ] Mỗi thành viên trình bày phần mình hiểu sâu.
- [ ] Chuẩn bị trả lời: vì sao chọn kiến trúc/công nghệ, bảo vệ balance thế nào, OTP ở đâu, rules ra sao, chatbot không bypass giao dịch thế nào.

## 18. Google Play Store/release

- [x] Application ID production đã khóa: `com.tnbank.mobile`; debug/staging chỉ dùng suffix.
- [x] App cấu hình `compileSdk/targetSdk 36`, đáp ứng yêu cầu app mới Android mobile từ 31/08/2026; vẫn kiểm tra lại Play Console ngay trước nộp.
- [ ] Tạo keystore upload/release và sao lưu an toàn; không commit.
- [ ] Tạo signed AAB release.
- [ ] Bật minify/shrink nếu phù hợp và test kỹ release build.
- [ ] Chuẩn bị app name, short/full description, icon, feature graphic, screenshots.
- [ ] Có privacy policy công khai.
- [ ] Khai báo Data safety đúng với auth, location, camera, eKYC, tài chính, chat và dữ liệu payment chuyển tới VNPay qua trình duyệt/Worker; nêu rõ app không thu thập/lưu dữ liệu thẻ.
- [ ] Giải thích permission nhạy cảm và chỉ xin khi cần.
- [ ] Kiểm tra content rating, target audience và category.
- [ ] Dùng internal testing để kiểm tra sớm, sau đó thực hiện các bước closed/open testing mà Google Play yêu cầu cho tài khoản hiện tại.
- [ ] Nếu là personal account tạo sau 13/11/2023: có tối thiểu 12 tester opt-in liên tục 14 ngày trong closed test, sau đó nộp production-access application và dự phòng thời gian Google review.
- [ ] Phát hành bản production/public trên Google Play. Internal, closed hoặc open testing không thay thế yêu cầu của đề bài rằng bất kỳ người dùng nào cũng có thể tải và cài app.
- [ ] Xử lý tester/access instructions cho tài khoản officer/customer.
- [ ] Xác minh app tải/cài/chạy được từ track trên điện thoại không dùng máy dev.
- [ ] Xác minh production listing công khai từ một tài khoản/thiết bị không thuộc danh sách tester.
- [ ] Ghi lại versionCode/versionName, commit/tag và release notes.
- [ ] Kiểm tra chính sách/target SDK mới nhất ngay trước lúc nộp vì Google Play thay đổi theo thời gian.

Nguồn chính thức cần kiểm tra lại khi release:

- [Google Play target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Testing requirements for new personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348)

## 19. Traceability matrix khung

| ID | Yêu cầu | Feature/code | Test bằng chứng | Report | Rubric |
|---|---|---|---|---|---|
| FR-01 | Hai vai trò và phân quyền | Auth/Profile | TC-AUTH-* | Ch. 6, 13 | User profiles 1.0 |
| FR-02 | eKYC/biometric | KYC | TC-KYC-* | Ch. 6, 13 | Security 1.0 |
| FR-03 | Mọi transaction qua 2FA | OTP/Transaction | TC-OTP-* | Ch. 8, 13 | Security 1.0 |
| FR-04 | Checking/saving/mortgage | Accounts | TC-ACC-* | Ch. 6, 14 | Account 0.5 |
| FR-05 | Nội bộ/liên ngân hàng | Transfer | TC-TRX-* | Ch. 8, 14 | Transaction 1.0 |
| FR-06 | Payment provider | Payment | TC-PAY-* | Ch. 8, 14 | Transaction 1.0 |
| FR-07 | Bills/top-up/ticket/hotel/e-commerce | Utilities | TC-UTL-* | Ch. 14 | Utilities 0.5 |
| FR-06A | VNPay Sandbox v2.1.0: 2FA, Return/IPN/QueryDR, idempotency | Payment/Worker | TC-PAY-VNP-* | Ch. 8, 13, 14 | Transaction 1.0 + Security 1.0 |
| FR-07A | Hub 6 mục và sáu luồng domain-specific tới receipt | Utilities 5B | TC-UTL-5B-* | Ch. 9, 14 | Utilities 0.5 + UI 1.0 |
| NFR-SEC-05B | Firestore authoritative; KV không dùng cho tiền/hold; no secret/PII leak | Worker/Rules/Data | TC-SEC-5B-* | Ch. 7, 11, 13 | Architecture + DB design |
| FR-08 | Location/branch/shortest walking path | Map | TC-MAP-* | Ch. 14 | Navigation 0.5 |
| FR-09 | Chatbot + activity links | Chatbot | TC-CHAT-* | Ch. 14 | Chatbot 0.5 |
| TR-01 | Cloud/database persistence | Data/Backend | TC-DATA-* | Ch. 11-13 | DB design 1.0 |
| TR-02 | Play Store deployment | Release | TC-REL-* | Ch. 16 | Technical requirement |
| DOC-01 | Diagrams/report/UI | Documentation | Review checklist | Toàn report | A&D + report 4.0 |

Khi triển khai, mở rộng bảng này đến từng acceptance criterion; không chỉ giữ ở mức epic.

## 20. Risk register

| Rủi ro | Xác suất | Tác động | Giảm thiểu | Trigger/fallback |
|---|---|---|---|---|
| Scope quá lớn | Cao | Cao | P0 trước, vertical slice, weekly demo | Nếu trễ >1 tuần: giảm polish phụ, không cắt requirement |
| OTP/SMS tốn phí hoặc quota | Trung bình | Cao | Test provider/emulator, abstraction | Dùng OTP test account được ghi rõ khi demo |
| VNPay Return/IPN/QueryDR hoặc merchant URL cấu hình sai | Trung bình | Cao | Tích hợp thật ở Staging sớm, HMAC test vector, public HTTPS health check, status server-authoritative | Giữ payment `PENDING`, reconcile QueryDR/manual; không fulfill từ Return/client |
| Dùng KV cho payment/hold gây stale read/double booking | Trung bình | Rất cao | Firestore transaction là nguồn sự thật; KV chỉ cache/ảnh | Block release nếu order/hold/payment phụ thuộc KV eventual-consistency |
| Hai người giữ cùng ghế/phòng/tồn kho | Trung bình | Cao | Transaction, unique marker, lock order ổn định, TTL/lazy expiry, concurrency test | Chỉ một hold thắng; loser nhận `RESOURCE_UNAVAILABLE` và refresh |
| Vượt quota Firebase Spark/Workers Free do search/polling/ảnh | Trung bình | Cao | Pagination, cache catalog, backoff+jitter, dừng polling terminal/background, quota dashboard | Thu nhỏ seed, bật demo fallback có nhãn; không bỏ security/reconciliation |
| Face matching/eKYC phức tạp | Cao | Cao | Officer-assisted enrollment, MobileFaceNet descriptor server-only, active-liveness và cosine threshold cấu hình; kiểm thử mismatch/replay | Nếu model không ổn định trên thiết bị thật, giữ officer-assisted review và không tuyên bố chuẩn sinh trắc ngân hàng |
| Tile/route provider quota hoặc mất mạng | Trung bình | Trung bình | MapLibre adapter, attribution, cache theo policy, Valhalla retry | Video fallback, dữ liệu branch cục bộ; production dùng tile/route provider có SLA hoặc self-host |
| Groq hết quota/rate limit hoặc gián đoạn | Cao trong gói giới hạn | Trung bình | Groq primary, quota header, timeout, circuit breaker và Cloudflare Workers AI adapter | Chuyển Cloudflare cho lỗi được phép; probe và quay lại Groq sau reset |
| Cloudflare Workers AI cũng hết quota/lỗi | Thấp-Trung bình | Trung bình | Theo dõi usage, model config và timeout riêng | Trả FAQ/rule-based response, không crash và không cho phép giao dịch qua chat |
| AI trả lời sai/hallucination | Cao | Cao | Intent schema, controlled tool, fallback FAQ | Không cho AI tự tạo/commit giao dịch |
| Sai số dư/double spend | Trung bình | Rất cao | Backend atomic transaction, ledger, idempotency, concurrency test | Block release nếu reconciliation lỗi |
| Security Rules sai | Trung bình | Rất cao | Emulator rules test và deny-by-default | Block release nếu cross-user access được |
| Play testing/review chậm hoặc từ chối | Cao nếu dùng personal account mới | Cao | Tạo Play app tuần 1; tuyển 12+ tester; bắt đầu closed test chậm nhất tuần 2; target API 36; privacy/data safety đầy đủ | Theo dõi opt-in 14 ngày, nộp production access ngay khi đủ điều kiện; giữ bằng chứng submission/review |
| Một thành viên vắng | Trung bình | Cao | Reviewer chéo, docs, shared credentials an toàn | Reassign theo module ownership |
| Báo cáo lệch code | Trung bình | Trung bình | Docs-as-you-go, update mỗi PR lớn | Freeze diagram ở RC1 và review chéo |

## 21. Self-assessment độc lập theo rubric

### Architecture - 1.0

- [ ] Architecture diagram rõ ràng.
- [ ] Công nghệ được liệt kê đúng với code.
- [ ] Giải thích trade-off và lý do chọn từng công nghệ.
- [ ] Có security/trust boundary và deployment diagram.
- Evidence: `________________________`
- Điểm tự chấm: `____ / 1.0`

### Analysis & Design - 3.0

Class diagrams - 1.0:

- [ ] Đúng, đầy đủ class cốt lõi và quan hệ.
- [ ] Khớp code cuối.
- Evidence: `________________________`
- Điểm: `____ / 1.0`

UI - 1.0:

- [ ] Đẹp, chuyên nghiệp, nhất quán.
- [ ] Dễ dùng và thực hiện đầy đủ chức năng.
- Evidence: `________________________`
- Điểm: `____ / 1.0`

Database design - 1.0:

- [ ] ERD đúng, đủ entity/table/collection và quan hệ.
- [ ] Có data dictionary, security và giải thích denormalization nếu có.
- Evidence: `________________________`
- Điểm: `____ / 1.0`

### Features - 5.0

- [ ] User profiles ổn định, đầy đủ. Điểm: `____ / 1.0`
- [ ] Security/eKYC/2FA ổn định, đầy đủ. Điểm: `____ / 1.0`
- [ ] Account management ổn định, đầy đủ. Điểm: `____ / 0.5`
- [-] Transaction management đạt code/test/deploy; chờ manual UI/device evidence trước khi tự chấm. Điểm: `____ / 1.0`
- [-] Utilities vertical slice cũ đạt code/test/deploy; EPIC 5B Hub 6 giao diện và VNPay thật chưa triển khai nên chưa được tự chấm hoàn thành mức 3. Điểm: `____ / 0.5`
- [-] Navigation MapLibre/OSM + Valhalla đạt code/test/deploy, không cần Google key; chờ manual map/device evidence trước khi tự chấm. Điểm: `____ / 0.5`
- [-] Chatbot/deep links đạt code/test/deploy và live Groq primary/Cloudflare fallback; chờ authenticated Android deep-link/device evidence. Điểm: `____ / 0.5`
- Evidence tổng: `________________________`
- Điểm Features: `____ / 5.0`

### Báo cáo/demo - 1.0

- [ ] Theo mẫu Khoa, mục lục đúng, trình bày chặt chẽ.
- [ ] Không lỗi chính tả đáng kể.
- [ ] Tài liệu tham khảo đầy đủ.
- [ ] Video demo bao phủ toàn bộ tính năng.
- Evidence: `________________________`
- Điểm: `____ / 1.0`

### Tổng điểm độc lập

```text
Architecture          ____ / 1.0
Analysis & Design     ____ / 3.0
Features              ____ / 5.0
Report & Demo         ____ / 1.0
TOTAL                 ____ / 10.0
```

Không dùng công thức lỗi trong cột F của `Marking.xlsx` làm tổng duy nhất.

## 22. Master checklist tiến độ

### Giai đoạn A - Khởi động

- [ ] Xác nhận nhóm 2-3 thành viên.
- [ ] Xác nhận deadline, ngày demo, ngày nộp report/video/store link.
- [ ] Xác nhận mẫu báo cáo Khoa.
- [ ] Xác nhận giảng viên chấp nhận sandbox/test mode cho payment/OTP/eKYC/catalog.
- [ ] Xác minh loại/ngày tạo Play Console account, target API hiện hành và yêu cầu 12 tester/14 ngày có áp dụng hay không.
- [x] Chốt TNBANK / `com.tnbank.mobile` / Java XML / target API 36.
- [-] GitHub repository `TrungNguyenIT-SE/MOBILE-FINAL` đã tạo, initial push nhánh `main` hoàn tất; còn project board và communication channel.
- [ ] Phân công owner/reviewer.
- [ ] Chốt permission matrix, data contract và business rule tối thiểu cho auth/account/transaction; chưa làm bộ tài liệu phân tích hoàn chỉnh.

### Giai đoạn B - Nền tảng sản phẩm

- [x] Android Java project build được bằng wrapper, Java 17/JDK 21, API 36.
- [x] MVVM/Repository/ViewBinding/Navigation/UI state skeleton và feature implementations.
- [x] Firebase Development/Staging/Production tách build type và project.
- [x] Firebase Spark Auth/Firestore + Cloudflare Worker/KV baseline và secrets đã deploy Dev/Staging/Production.
- [x] Security Rules deny-by-default, owner/role allowlist và emulator tests.
- [x] CI workflow build/lint/unit/Rules/integration đã xanh tại run #3 attempt 2, run #4 sau cấu hình live AI và [run #5](https://github.com/TrungNguyenIT-SE/MOBILE-FINAL/actions/runs/46249253109) sau chuyển MapLibre; Actions secret Firebase debug đã cấu hình và APK/report artifact đã upload.
- [ ] Seed/reset demo.
- [x] Vertical slice login -> role -> dashboard -> profile chạy được và có connected navigation tests.

### Giai đoạn C - Sản phẩm P0

- [-] User profiles hoàn thiện code/cloud; chờ device recording và password-recovery delivery evidence.
- [-] Authentication/authorization hoàn thiện Rules/Worker/navigation tests; chờ staging cross-user/device evidence.
- [-] Officer tạo customer và account theo lựa chọn đạt emulator; khoản nộp ban đầu tại quầy có transaction/ledger/audit; chờ deploy live và Android device evidence.
- [-] eKYC capture/KV/review/status đạt code/integration; chờ authenticated cloud/device evidence.
- [-] OTP/2FA TTL/attempt/cooldown/replay đạt test; chờ manual UI và production-provider decision.
- [-] Three account types hoàn thiện Android/Worker và test emulator; chờ cloud UI evidence.
- [-] Deposit/withdraw/history hoàn thiện local với atomic ledger/idempotency và index đã deploy 3/3; chờ authenticated cloud evidence.
- [-] Internal/interbank transfer đạt code/integration/concurrency; chờ authenticated device evidence.
- [x] Atomic ledger/idempotency/replay/concurrency assertions đạt.
- [-] HMAC payment sandbox đạt code/integration; chờ provider/lecturer acceptance và manual success/reversal evidence.

### Giai đoạn D - Sản phẩm P1

- [-] Electricity/water payment đạt code/integration; chờ Android manual receipt evidence.
- [-] Mobile top-up đạt code/integration; chờ Android manual receipt evidence.
- [-] Flight/movie/hotel/e-commerce đạt code/integration; chờ ít nhất một manual receipt cho từng nhóm.
- [ ] EPIC 5B Hub 6 mục + sáu giao diện domain-specific + shared checkout/receipt.
- [ ] VNPay Sandbox thật ở Staging qua 2FA/high-value face, Return/IPN/QueryDR và verified App Link.
- [ ] Firestore atomic hold cho ghế/phòng/tồn kho, migration tương thích và feature flag rollback.
- [-] MapLibre/OpenFreeMap tiles + branch markers đạt authenticated AVD evidence và không cần key; còn current-location thực trong vùng phục vụ + route polyline device evidence.
- [x] Shortest walking route selection đạt unit + live route smoke.
- [-] Chatbot UI/backend và live Groq/Cloudflare routing đạt; chờ authenticated Android deep-link/device regression.
- [x] Deep links và monthly transaction aggregate query có allowlist/auth/integration tests.

### Giai đoạn E - Chất lượng và phát hành sản phẩm

- [x] Android + Worker unit tests cho logic tài chính, security, navigation, utilities và AI router.
- [x] Firebase Auth/Firestore emulator integration end-to-end.
- [-] 6/6 Android connected tests đạt; còn manual regression đủ bảy feature trên thiết bị thật.
- [x] Firestore Security Rules unit tests và anonymous cloud deny smoke.
- [x] Concurrency/idempotency/replay/ledger assertions đạt.
- [-] AVD responsive hierarchy 3 cấu hình đạt; còn camera/biometric/location/TalkBack trên thiết bị thật.
- [x] Accessibility/UI polish EPIC 8 đạt build/unit/lint, contrast AA và zero accessibility lint warning.
- [ ] Không còn Blocker/Critical.
- [ ] Signed AAB/APK.
- [ ] Play listing, privacy policy và Data safety.
- [ ] Internal testing pass.
- [ ] Closed test đủ 12 tester/14 ngày và production access được phê duyệt nếu tài khoản thuộc diện bắt buộc.
- [ ] Nộp và xác minh production/public Google Play release.

### Giai đoạn F - Phân tích và thiết kế theo sản phẩm thực tế

- [ ] Hoàn thành FR/NFR/BR/use cases từ hành vi cuối của app.
- [x] Hoàn thành wireframe/UI flow as-built trong `docs/EPIC8_UI_UX_ACCESSIBILITY.md`.
- [ ] Hoàn thành architecture decision records.
- [ ] Hoàn thành ERD/data dictionary khớp database.
- [ ] Hoàn thành class/use case/component/deployment diagrams khớp code.
- [ ] Hoàn thành traceability matrix.

### Giai đoạn G - Báo cáo, demo và bàn giao

- [ ] Báo cáo hoàn chỉnh.
- [ ] Diagrams khớp code.
- [ ] Video hoàn chỉnh và link xem được.
- [ ] Source code clean và README đầy đủ.
- [ ] Test accounts/demo data.
- [ ] Slide và kịch bản bảo vệ.
- [ ] Backup toàn bộ deliverable.
- [ ] Tự chấm độc lập đạt mục tiêu.

## 23. Cổng kiểm soát cuối cùng trước khi nộp

### Gate 1 - Completeness

- [ ] Mỗi dòng business requirement trong PDF có implementation và evidence.
- [ ] Mỗi technical requirement có deliverable.
- [ ] Không có feature chỉ là mockup tĩnh mà không có luồng nghiệp vụ.

### Gate 2 - Correctness

- [ ] Số dư và ledger đối soát đúng.
- [ ] Mọi transaction đều qua 2FA trước persistence.
- [ ] High-value flow có xác minh bổ sung.
- [ ] Role và ownership được enforce phía backend.

### Gate 3 - Stability

- [ ] Regression pass trên release build.
- [ ] Demo script chạy ba lần liên tiếp không lỗi blocker.
- [ ] Có fallback hợp lý cho dịch vụ ngoài.

### Gate 4 - Presentation

- [ ] UI chuyên nghiệp và nhất quán.
- [ ] Report đúng mẫu, không lỗi, có reference.
- [ ] Video rõ và đủ tính năng.
- [ ] Team giải thích được kiến trúc và quyết định kỹ thuật.

### Gate 5 - Distribution

- [ ] App được ký đúng.
- [ ] Cài từ Google Play production listing công khai thành công trên thiết bị/tài khoản không thuộc nhóm tester.
- [ ] Link source/report/video/store có quyền truy cập đúng.

## 24. Việc cần làm ngay trong phiên tiếp theo

1. Tạo GitHub Project board/branch protection, thêm thành viên, phân công owner/reviewer và chốt communication channel; repository, secret, clean clone và CI đã hoàn tất.
2. Xác nhận nhóm 2-3 người, deadline, mẫu báo cáo, sandbox acceptance và loại/ngày tạo Play Console account.
3. Nếu bị áp dụng chính sách personal account mới, tạo app record/closed track và tuyển 12+ tester ngay để bắt đầu chuỗi 14 ngày.
4. Hoàn tất device evidence còn lại cho current location trong vùng phục vụ, polyline và Valhalla route; OpenFreeMap tiles/attribution/markers trên authenticated AVD đã đạt, không cần Google Billing/API key. Groq + Workers AI đã hoàn tất.
5. Chốt với giảng viên việc dùng VNPay Sandbox, SMS OTP demo và app-level face matching high-value; không gọi adapter HMAC nội bộ là tích hợp VNPay.
6. Thực hiện EPIC 5B theo thứ tự sản phẩm: contract/migration/feature flag → Hub/shared checkout + 2FA → hóa đơn + VNPay Staging → phim/seat hold → top-up → flight/hotel → shopping.
7. Tạo seed/reset demo ổn định; chạy authenticated cloud/device regression đủ EPIC 1-8/5B, TalkBack/Accessibility Scanner và lưu evidence đã redact.
8. Rà soát `npm audit` (production hiện 0; toàn bộ cây gồm dev tool còn 14 moderate, 5 high), cập nhật dependency an toàn; hoàn thiện permission matrix, data dictionary/retention, test matrix và ledger/payment reconciliation; sửa Blocker/Critical rồi feature freeze.
9. Tạo signed release AAB, internal/closed test; sau RC hoàn thiện FR/NFR/BR/use cases, diagrams, traceability, report, video, slide và production/public release.

## 25. Nhật ký quyết định và tiến độ

| Ngày | Quyết định/thay đổi | Lý do | Người duyệt | Ảnh hưởng |
|---|---|---|---|---|
| 24/11/2026 | Chọn baseline Android Java + MVVM + Firebase | Bám yêu cầu môn học và ưu tiên cloud DB của đề | Chờ nhóm xác nhận | Kiến trúc, phân công, timeline |
| 24/11/2026 | Dùng checklist chấm độc lập | Rubric có lỗi công thức cột F | Chờ nhóm xác nhận | Tự đánh giá |
| 24/11/2026 | Sản phẩm trước, phân tích/diagram/báo cáo sau feature freeze | Ưu tiên app chạy được và làm tài liệu khớp implementation thực tế | Theo yêu cầu người dùng | Definition of Done, timeline, master checklist |
| 25/11/2026 | EPIC 1 dùng email/password; role/status đối chiếu claim + Firestore; thao tác officer qua backend đặc quyền | Không đổi session officer, không tin role từ client, bắt buộc audit và cô lập dữ liệu | Theo kế hoạch đã chốt | Android UI, backend, Rules, emulator tests |
| 25/11/2026 | Giữ Firebase Spark; thay Cloud Functions bằng Cloudflare Workers Free; storage ban đầu dự kiến private R2 | Không yêu cầu Firebase Blaze nhưng vẫn giữ secret và quyền Admin ở server | Theo yêu cầu người dùng | Kiến trúc, EPIC 1, deploy, eKYC/file storage, CI; storage được thay tiếp ngày 28/11 |
| 25/11/2026 | Deploy Worker + Rules/Indexes, bootstrap officer và live smoke Dev/Staging/Production | Xác minh kiến trúc Spark + Worker chạy thật trước EPIC tiếp theo | Theo yêu cầu người dùng | EPIC 1 cloud đạt; còn Android device/CI/review |
| 28/11/2026 | EPIC 2 chuyển từ R2 subscription sang Workers KV Free private; officer-assisted eKYC, BiometricPrompt và OTP sandbox HMAC/TTL/attempt/cooldown/replay marker | Không yêu cầu thẻ, vượt quota Free thì request thất bại thay vì phát sinh phí; vẫn cô lập ảnh/secret server-side | Theo yêu cầu người dùng | Ba KV namespace + Worker đã deploy; local test đạt; cloud UI evidence và proof giao dịch EPIC 4 còn chờ |
| 28/11/2026 | EPIC 3 dùng Worker + Firestore REST transaction cho account detail, savings policy, deposit/withdraw, history và double-entry ledger | Giữ Firebase Spark, không cho client sửa balance, chống double-spend/replay bằng transaction + idempotency | Theo yêu cầu người dùng | Android/Worker/test đạt; Worker + Rules/Indexes đã deploy và xác minh 3 môi trường; transfer OTP/face proof đã hoàn tất tại EPIC 4 |
| 28/11/2026 | EPIC 4 dùng prepare/commit transfer, OTP gắn transfer ID, face proof TTL, Firestore transaction và HMAC payment callback | Chống double-spend/replay, retry không trùng transaction, callback giả bị từ chối; secret tách theo environment | Theo yêu cầu người dùng | Unit/lint/emulator/Android build đạt; Worker + Rules deploy 3/3, cloud health và fake-signature smoke 3/3 đạt; chờ manual UI/device evidence |
| 28/11/2026 | EPIC 5 gom bill/top-up/flight/movie/hotel/e-commerce vào utility order chuẩn hóa | Dùng chung confirmation, OTP, idempotency, atomic ledger, receipt và signed reversal để giảm sai lệch giữa các tiện ích | Theo yêu cầu người dùng | 20 unit tests, lint, emulator, Android build đạt; Worker + Rules deploy 3/3; cloud auth/fake-signature smoke đạt; chờ manual UI evidence |
| 03/12/2026 | Lập và rà soát EPIC 5B: hub 6 trải nghiệm, 2FA/high-value face cho mọi payment, Firestore atomic hold và VNPay Sandbox v2.1.0 qua Worker | Màn generic chưa đạt UI mức 3; đề bắt buộc mọi transaction qua 2FA; KV eventual-consistency không phù hợp khóa tài nguyên; VNPay cần HMACSHA512, IPN, QueryDR và idempotency | Theo yêu cầu người dùng + đối chiếu PDF/rubric/tài liệu chính thức | Kế hoạch `[ ]`; Staging là môi trường VNPay thật ưu tiên, hóa đơn + VNPay là vertical slice đầu, sau đó seat map/top-up/flight/hotel/shopping; không đánh dấu adapter sandbox cũ là VNPay hoàn tất |
| 28/11/2026 | EPIC 6 ban đầu dùng Google Maps SDK/Fused Location trên Android và Valhalla pedestrian routing qua Worker | Haversine chỉ shortlist; quyết định cuối bằng walking distance; không nhúng route credential, có fallback khi location/provider lỗi | Theo yêu cầu người dùng | Worker/Valhalla code-test-deploy đạt; lựa chọn Google Maps được thay thế ngày 29/11 vì Billing yêu cầu nạp trước |
| 28/11/2026 | EPIC 7 dùng Groq primary → Cloudflare Workers AI fallback → rule-based safety net | Fallback tuần tự theo status, retry-after, persistent circuit breaker, server intent/deep-link allowlist, redaction và controlled aggregate tool | Theo yêu cầu người dùng | 38 unit tests/lint đạt; secrets có ở 3/3 environment; live Groq và circuit-open Cloudflare fallback đạt; thay model Cloudflare đã deprecated bằng `@cf/google/gemma-4-26b-a4b-it`; Worker deploy/health 3/3 đạt; còn authenticated Android/device evidence |
| 29/11/2026 | EPIC 8 chuẩn hóa Material 3 design tokens, privacy-by-default và accessibility state | UI ngân hàng phải đọc được, không lộ dữ liệu mặc định, dùng được khi font/màn hình thay đổi và không phụ thuộc màu | Theo yêu cầu người dùng | Build/unit/lint và 6/6 connected tests đạt; contrast AA; AVD hierarchy 3 cấu hình đạt; còn manual TalkBack/Accessibility Scanner và screenshot thiết bị thật trước release |
| 29/11/2026 | Chọn GitHub remote `TrungNguyenIT-SE/MOBILE-FINAL`, initial push commit `4e19450` và đồng bộ backlog/checklist theo implementation/evidence thực tế | Kế hoạch tuần/master checklist còn nhiều mục stale dù EPIC 0-8 đã có code/test/deploy | Theo yêu cầu người dùng | Clean clone, Actions run #3, run #4 sau live AI và run #5 sau chuyển MapLibre đều xanh; giữ `[-]` cho authenticated map/device evidence, release và submission docs |
| 29/11/2026 | Chuyển Google Maps SDK sang MapLibre Native + OpenStreetMap style, giữ Fused Location + Valhalla | Google Cloud Billing yêu cầu nạp trước tối thiểu 800.000 VND; mục tiêu dự án là không phát sinh phí | Theo yêu cầu người dùng | Loại bỏ Google key/billing/dependency/manifest; thêm MapLibre 13.7.1, attribution và lifecycle; automated test + CI run #5 đạt; chờ device/map-screen evidence cuối |
| 29/11/2026 | Khởi tạo MapLibre lazy tại màn hình bản đồ và bỏ fade animation ở root navigation | AVD API 36 tạo đủ Login view nhưng transition bị kẹt, giữ app surface đen đến khi người dùng chạm | Logcat + WindowManager/SurfaceFlinger + cold-start screenshot | Login hiển thị ngay sau cold start, không crash/ANR; unit, assemble, lint, connected tests 6/6 và Actions run #6 đạt |
| 30/11/2026 | Chuẩn hóa form Officer tạo/sửa customer: lịch ngày sinh `dd/MM/yyyy`, ISO ở API, số Việt Nam → E.164 và lỗi theo từng trường | Dữ liệu trong ảnh bị chặn vì địa chỉ `hcm` dưới 5 ký tự; số `036…` chưa ở E.164 nhưng UI cũ chỉ báo lỗi chung | Theo yêu cầu người dùng + device diagnosis | 14/14 unit, build, lint, 6/6 connected tests, calendar/device evidence và Actions run #7 đạt; không đổi Worker contract |
| 30/11/2026 | Lập EPIC 8B UI/UX Big Update và art direction nguyên bản cho TNBANK | UI hiện tại đạt baseline chức năng/accessibility nhưng chưa có hierarchy, component và hình ảnh ở mức sản phẩm ngân hàng số cao cấp | Theo yêu cầu người dùng | Ưu tiên Login, Customer Home và Transfer trước; bổ sung asset manifest, prompt logo/banner/background, quality gate và rollout đến Officer; trạng thái chưa triển khai |
| 30/11/2026 | Triển khai premium vertical slice EPIC 8B bằng Java/XML, asset WebP và Material Components | Nâng hierarchy/brand/trải nghiệm nhưng giữ nguyên repository, role, OTP và transaction boundary | Theo yêu cầu người dùng | App shell 5 mục, Account List destination, Splash/Login/Home/Transfer/Utilities/Security/Map/Chat/Officer đã nâng cấp; unit/lint/assemble và 6/6 connected tests đạt; còn manual authenticated/responsive/TalkBack evidence và polish nâng cao |
| 30/11/2026 | Visual remediation EPIC 8B v2 cho Splash/Login/Home/Profile/Transfer/Map | Ảnh AVD cho thấy native Splash trắng/logo khuất, logo Login thiếu tương phản, nhiều màn hình còn phẳng và camera map fit tọa độ AVD ngoài Việt Nam | Theo phản hồi và 6 screenshot của người dùng | Đồng bộ native/in-app Splash, white/gold logo plate, premium identity/stepper/action card, OSM raster + 120km service guard + offline branch/route fallback; unit/lint/assemble và 6/6 connected tests đạt, có emulator evidence v2 |
| 30/11/2026 | Thay basemap lỗi DNS bằng OpenFreeMap vector primary → CARTO raster fallback | `tile.openstreetmap.org` trả NXDOMAIN trên cả Windows và AVD dù Internet/DNS khác vẫn hoạt động, nên MapLibre chỉ render background + marker | Host/AVD DNS, HTTP probe, MapLibre native log và screenshot người dùng | Hai provider không key đã probe HTTP 200; thêm timeout, automatic failover, lỗi/retry riêng; authenticated AVD log xác nhận style/sprite/font/vector tile HTTP 200 và screenshot có đường/nhãn TP.HCM |
| 30/11/2026 | Polish Map/Bottom navigation/Chat/Utilities theo phản hồi trực quan | Marker cùng màu khó phân biệt, bottom bar chật, provider/role lẫn vào nội dung chat, banner tiện ích bị chữ đè | Theo phản hồi và screenshot của người dùng | Hai marker khác hình/màu + legend; bottom bar chốt 80dp sau khi loại padding gây cắt; mã khách hàng/eKYC thành hai card và Việt hóa status; location thiết bị không còn bị ép về TP.HCM; speaker label tách bubble, ẩn provider/CTA `null`, banner artwork-only; unit/lint/assemble và connected tests 6/6 đạt |
| 30/11/2026 | Chuẩn hóa feedback form và lỗi nghiệp vụ | Chữ đỏ rời rạc khó quét, không phân biệt lỗi/cảnh báo/thành công/thông tin | Theo yêu cầu người dùng | `FeedbackRenderer` và bộ banner semantic có icon/title/body/accessibility đã áp dụng cho sai mật khẩu, thiếu số dư, validation, OTP/eKYC, account/history, map/chat và officer; unit/lint/assemble đạt, connected test chờ mở lại AVD |
| 01/12/2026 | Thay face-proof demo bằng xác thực sinh trắc mạnh có chữ ký | Camera selfie bất kỳ trước đây bị backend gán `MATCHED_DEMO`, không có liveness/matching/cryptographic attestation và không tương đương Face ID | Rà soát bảo mật theo yêu cầu người dùng | Bỏ upload ảnh giao dịch; dùng `BIOMETRIC_STRONG`, Android Keystore P-256, challenge nonce 2 phút, server verify ECDSA và proof 5 phút consume một lần. Android compile/unit, Worker 42 unit + lint và emulator integration đạt; còn physical-device Class 3 smoke test |
| 02/12/2026 | Bắt buộc eKYC khi Officer mở khách hàng và tách OTP → face cho giao dịch cao | Đề yêu cầu Officer hỗ trợ khách hàng cung cấp sinh trắc; luồng cũ cho customer tự submit sau khi tài khoản đã tồn tại và UI OTP/face nằm chung một form | Đối chiếu lại `FinalProject_2026_2027.pdf` và yêu cầu người dùng | Tạo phiên onboarding gồm hai mặt CCCD + MobileFaceNet template; chỉ tạo customer khi phiên `READY`. Giao dịch từ 10 triệu phát hành OTP proof trước, sau đó face match + strong biometric, consume hai proof nguyên tử. Android 8/8 instrumentation, unit/lint/assemble, Worker 42/42, Rules 8/8 và integration 1/1 đạt |
| 02/12/2026 | Thêm quét chuyển động khuôn mặt trước xác thực giao dịch | Cần demo trực quan bằng webcam laptop/AVD như luồng face-liveness, nhưng không được hạ thấp bảo mật thành camera-only | Theo yêu cầu người dùng | CameraX + ML Kit phân tích on-device, thử thách ngẫu nhiên trái/phải/lên/xuống với center gate, tracking, stable-frame và timeout; không lưu/gửi video, sau khi qua vẫn dùng Class 3 + Keystore signature. Chờ AVD webcam/physical-device evidence |
| 02/12/2026 | Bổ sung chọn ảnh CCCD từ thư viện và sửa preview selfie bị phản chiếu | Cần demo eKYC thuận tiện trên điện thoại/AVD và hiển thị đúng bên trái/phải của người dùng | Theo yêu cầu người dùng | Mỗi mặt CCCD hỗ trợ chụp hoặc chọn `image/*`, sao chép an toàn vào cache riêng, giới hạn 20 MB trước pipeline chuẩn hóa; camera liveness vẫn dùng camera trước nhưng đảo riêng lớp preview, không thay đổi frame ML Kit. Android unit/lint/assemble đạt |
| 02/12/2026 | Sửa CameraX trên AVD một camera và kiểm tra nội dung ảnh CCCD | AVD `Resizable_Experimental` chỉ công bố camera `BACK`, webcam host vẫn mirror; kiểm tra cũ chỉ xác nhận file ảnh nên có thể chọn ảnh không phải CCCD | Theo lỗi và ảnh minh họa của người dùng | CameraX được prewarm, ưu tiên front rồi fallback back/webcam, hiệu chỉnh mirror riêng cho emulator, có loading overlay và chỉ tính timeout khi preview `STREAMING`; OCR bundled + face detection kiểm tra đúng mặt/các trường CCCD offline trước face enrollment. Unit 23/23, instrumentation 8/8, lint và assemble đạt |
| 02/12/2026 | Đồng bộ eKYC Worker, preview CCCD, địa chỉ và hướng liveness | Worker Development cũ thiếu route onboarding; URI ảnh giữ nguyên làm ImageView cache; nhãn dropdown chồng viền; yaw của webcam AVD vẫn nằm trong frame mirror | Theo lỗi và screenshot người dùng | Deploy Worker Dev version `81bd501e-65ec-4e6e-bf97-a3e98231ba93`; mỗi lần chọn/chụp tạo file cache URI mới và xóa file cũ; nhãn tỉnh/phường tách khỏi outline; đảo riêng Euler Y cho webcam fallback. Worker 42/42 + lint, Android 23/23 + lint/assemble + instrumentation 8/8 đạt |
| 30/11/2026 | Tái cấu trúc Officer workspace và password-reset UX | Officer cũ hiển thị toàn bộ form dài cùng lúc; dialog reset password mặc định không đồng bộ brand | Theo yêu cầu người dùng | Officer có banner + lưới 4 thẻ icon, form contextual đóng/mở và giữ state khi rotate; reset dialog dùng logo/copy/privacy/validation TNBANK, Firebase email ưu tiên `vi`, có checklist branding template theo từng môi trường; unit/lint/assemble đạt |
| 01/12/2026 | Đồng bộ số dư tức thời, chuẩn hóa lịch sử và kiểm chứng transfer hai đầu | UI tiện ích bỏ qua số dư receipt, append trùng order và spinner không refresh khi số account không đổi; lịch sử cũ là text thô | Theo phản hồi người dùng | Local balance update + authoritative reload, upsert/dedupe `orderId`, receipt/history card và metadata direction/counterparty; integration tra cứu đúng/sai account, source debit, destination credit, utility balance và unique history đạt |
| 01/12/2026 | Chuẩn hóa địa chỉ hai cấp, mở account theo yêu cầu và khoản nộp ban đầu tại quầy | Đề chỉ quy định ba loại account có thể có, không bắt buộc mỗi customer sở hữu cả ba; Việt Nam không còn cấp huyện từ 01/07/2025 | Đối chiếu PDF, Marking.xlsx và phản hồi người dùng | Customer/Officer dùng chung Tỉnh/Thành phố → Phường/Xã/Đặc khu; Officer chọn account cần mở, tiền mặt ban đầu tạo transaction + double-entry ledger + audit; Customer vẫn giữ `Nạp tiền tại quầy` |
| 01/12/2026 | Chuẩn hóa quản lý customer, Smart OTP tùy chọn và mật khẩu lần đầu | Loại bỏ hai nút khóa/vô hiệu trùng nghĩa; cho phép chọn SMS OTP hoặc Smart OTP không chờ SMS; không cho phép tiếp tục dùng mật khẩu tạm | Theo yêu cầu người dùng | `ACTIVE/LOCKED/DELETED`, xóa Auth identity + giữ tombstone/audit sau khi kiểm tra số dư; Smart OTP HMAC/salt/pepper + lockout + OTP TTL/replay, fallback SMS OTP demo; first-login password gate 4 tiêu chí realtime; unit/lint/build/integration/Rules đạt; Worker + Rules đã deploy Dev/Staging/Production và health 3/3 đạt |

| 02/12/2026 | Mở bổ sung account, mở rộng Officer financial view và chatbot knowledge/deep link | Customer ban đầu có thể chỉ yêu cầu 1-2 loại account; cần tự mở phần còn thiếu có xác thực, Officer cần xem được số dư/lịch sử và AI cần biết toàn bộ chức năng/điều khoản | Theo yêu cầu người dùng | Customer self-service dùng eKYC + OTP one-time; Officer mở loại còn thiếu và xem 20 giao dịch có audit; chatbot có allowlist 17 intent, deep link các màn hình và knowledge base server-side. Worker 44/44 + lint, Android unit + assemble/lint và emulator integration đạt; đã deploy Dev `485153ec-b666-45c5-b999-9d2aee589572`, Staging `6545708a-d717-446b-9999-fc56285dc2fb`, Production `3f64b8af-227b-4676-b33c-831da5a173cb` |

| 02/12/2026 | Chuyển xác thực giao dịch cao sang face proof thuần trong app | `BIOMETRIC_STRONG`/Class 3 làm AVD và thiết bị không có phần cứng tương ứng bị chặn sau khi đã quét khuôn mặt thành công | Theo yêu cầu người dùng | Bỏ `BiometricPrompt` khỏi transfer; giữ active-liveness + MobileFaceNet server match + UID/transfer/OTP binding + TTL + replay protection. Chế độ `APP_FACE` được ghi rõ là demo app-level, không tuyên bố hardware-backed Face ID |
| 03/12/2026 | Tách hai nghiệp vụ Officer và đồng bộ hồ sơ eKYC khách hàng | Tạo khách hàng/Tìm quản lý chỉ ẩn hiện form trong dashboard; lịch sử là một khối text; API khách hàng không công bố CCCD/mẫu mặt đã đăng ký tại quầy | Theo phản hồi và ảnh kiểm thử người dùng | Hai navigation destination độc lập có toolbar/back stack; lịch sử dùng transaction card phân cấp chiều tiền, đối tác, nội dung và thời gian; `/v1/kyc/me` công bố nguồn hồ sơ cùng trạng thái CCCD hai mặt/mẫu mặt, màn hình khách hàng chỉ đọc đúng hồ sơ Officer đã đăng ký |
| 03/12/2026 | Chuẩn hóa tiêu đề Officer, ngày nhập và UI mở thêm account | Tiêu đề destination dài bị ellipsis; lịch sử giao dịch và chính sách tiết kiệm còn yêu cầu nhập ISO thủ công; checkbox sản phẩm và checkbox điều khoản không có phân cấp | Theo phản hồi và ảnh kiểm thử người dùng | Tiêu đề dùng nhãn ngắn như dashboard; mọi trường ngày có thể chỉnh sửa đều dùng lịch và hiển thị `dd/MM/yyyy`, chỉ chuyển ISO nội bộ khi gọi API; account option thành card có icon/mô tả/selected state, điều khoản nằm trong khối xác nhận riêng |
| 03/12/2026 | Bắt buộc tài khoản thanh toán khi tạo khách hàng | UI trước đây cho bỏ chọn Checking và Worker chấp nhận Saving/Mortgage-only nếu tiền nộp ban đầu bằng 0 | Theo xác nhận nghiệp vụ của người dùng | Checking được cố định trên form và luôn được Android gửi; Worker từ chối mọi create-customer thiếu Checking; Saving/Mortgage vẫn tùy chọn, mở bổ sung vẫn hỗ trợ tài khoản còn thiếu |
| 03/12/2026 | Thay badge chữ bằng logo ngân hàng thực tế | Danh sách liên ngân hàng và tóm tắt người nhận chỉ vẽ mã VCB/BIDV/MB… trên nền màu | Theo phản hồi người dùng | Bundle offline 15 logo tròn theo danh mục VietQR/BIN, ánh xạ CTG→ICB; dropdown, input đã chọn và recipient summary dùng logo thật, vẫn giữ code badge fallback; ghi nguồn và tuyên bố trademark trong `docs/BANK_LOGO_ASSETS.md` |
| 03/12/2026 | Chặn logo bitmap làm vỡ kích thước ô chọn ngân hàng | PNG tròn 512×512 bị `TextInputLayout.startIcon` dùng intrinsic size, làm field cao hàng trăm pixel và chữ xuống từng ký tự | Theo screenshot kiểm thử người dùng | Bọc riêng start icon bằng `FixedSizeDrawable` 32dp; dropdown 48dp và recipient summary 52dp vẫn dùng ảnh gốc qua `FIT_CENTER`; assemble/lint đạt |

Tiến độ tổng thể:

```text
Foundation          95%
P0 Features         80%
P1 Features         75%
Testing/Hardening   65%
Play Release         0%
Analysis/Design     10%
Report/Video         0%
Overall             50%
```

Mỗi cuối tuần cập nhật phần trăm dựa trên checklist đã đạt Definition of Done tương ứng, không dựa trên cảm tính hoặc số dòng code. Trong sáu tuần đầu, bảng tiến độ phải báo cáo sản phẩm trước Analysis/Design và Report/Video.
