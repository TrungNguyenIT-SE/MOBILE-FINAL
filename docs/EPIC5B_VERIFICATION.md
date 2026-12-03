# EPIC 5B verification — Utilities & Payments Big Update

## Cập nhật kiểm chứng bổ sung 03/12/2026

- Bổ sung fail-closed `VnPayUrlRules`: Android chỉ mở đúng HTTPS host/path VNPay Sandbox, chặn HTTP, host giả, user-info và endpoint sai trước Custom Tabs.
- Màn kết quả VNPay poll trạng thái server mỗi 4 giây khi foreground, dừng khi background/terminal và không dùng browser Return làm bằng chứng thanh toán.
- Sửa connected accessibility test để cuộn tới phần tử trong `NestedScrollView` trước khi kiểm tra ở font 200%; không bỏ qua AccessibilityChecks.
- Android trên ổ `N:`: `testDebugUnitTest assembleDebug lintDebug` PASS; connected `10/10` PASS trên `Resizable_Experimental`, API 36, 720x1280, font scale 2.0.
- Worker: ESLint PASS, unit `52/52` PASS, Firestore Rules `8/8` PASS, Auth/Firestore emulator integration `1/1` PASS.
- Bổ sung tài liệu as-built: `EPIC5B_ARCHITECTURE.md`, `EPIC5B_TEST_MATRIX.md`, `EPIC5B_ASSET_MANIFEST.md`.

Blocker ngoài local vẫn giữ nguyên: chưa có `VNPAY_TMN_CODE`/`VNPAY_HASH_SECRET` Staging và merchant portal nên chưa thể tạo live success/fail/cancel/IPN/QueryDR evidence; manual TalkBack/device/cloud-account matrix chưa hoàn tất.

## Cập nhật kiểm chứng 03/12/2026

- Worker unit `52/52`, ESLint, Firestore Rules `8/8` và emulator integration đều đạt.
- Integration đã lặp xanh `3/3` sau khi thêm cạnh tranh thật cho utility commit; hai request cùng order/OTP trả cùng một transaction, không double-debit.
- High-value Utilities đã nối đủ `OTP proof → active-liveness/face proof → consume atomically` cho cả TNBANK và VNPay; proof được bind với owner, order, pricing snapshot, amount và payment method.
- Flight, hotel và shopping có Firestore hold/lock transaction; test đồng thời xác nhận không oversell, không vượt room/seat capacity, cancel idempotent giải phóng tài nguyên.
- Hóa đơn có unique reference theo provider/customer/period; lần thanh toán thứ hai bị từ chối trong transaction và không đổi số dư.
- VNPay code `07` cùng trạng thái đảo/hoàn tiền `04/05/06/09` đi vào `REFUND_PENDING`/manual review, không bị hiển thị sai thành thất bại thông thường.
- Android `testDebugUnitTest + lintDebug + assembleDebug + assembleStaging` đạt; connected tests đạt `8/8` trên AVD.
- Worker Staging version `a5d6942f-521e-435a-8b0c-ef6bcc0bf52e` đã deploy. Health và `/.well-known/assetlinks.json` smoke đạt; Android package manager xác nhận domain Staging ở trạng thái `verified` cho `com.tnbank.mobile.staging`.
- Gate còn chặn Product Done: Staging chưa có secret `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET`; chưa thể tạo evidence thanh toán thật success/fail/cancel/QueryDR. Sáu flow authenticated và ma trận TalkBack/font 200%/320dp vẫn cần evidence thủ công.

Ngày kiểm tra: 03/12/2026. Trạng thái: foundation/vertical slice đã build; VNPay Staging chưa được tuyên bố end-to-end cho tới khi có merchant secret và evidence callback thật.

## Phạm vi đã triển khai

- Utilities Hub 2x3 và sáu destination riêng: hóa đơn, top-up, chuyến bay, phim, khách sạn và mua sắm.
- Shared checkout có catalog server-side, tài khoản nguồn, TNBANK/VNPay, confirmation, OTP sáu ô và result screen server-authoritative.
- Hóa đơn bắt buộc lookup trước checkout; ngày chuyến bay/khách sạn dùng date picker; phim có seat map và Firestore atomic hold 5 phút.
- Worker tự tính lại giá từ catalog, kiểm tra ownership/idempotency và tách ledger nội bộ khỏi external payment.
- VNPay v2.1.0: Payment URL HMACSHA512, HTTPS Return, IPN, chống callback giả/sai merchant/sai amount, duplicate terminal state và QueryDR reconciliation.
- Firestore Rules cấm Android ghi trực tiếp mọi order/payment/event/hold/lock và `utilityUniqueReferences`.

## Automated evidence

```text
functions: npm run lint                         PASS
functions: npm test                             PASS — 52/52
Rules:     npm run test:rules                   PASS — 8/8
Integration: npm run test:integration           PASS — 1/1 end-to-end
Concurrency regression (forced-exit reporter)  PASS — 3/3 consecutive runs
Android:   gradlew testDebugUnitTest            PASS
Android:   gradlew assembleDebug                PASS
Android:   gradlew lintDebug                    PASS
Android:   gradlew assembleStaging              PASS
Device:    gradlew connectedDebugAndroidTest    PASS — 8/8 on AVD
App Link:  Android domain verification          PASS — staging host verified
```

Các test mới bao phủ catalog sáu nhóm, server-derived pricing, seat catalog/state, money invariant, canonical Payment URL, HMACSHA512, minimum amount, GMT+7 date, success mapping và thứ tự field QueryDR.

Regression 03/12/2026 còn xác nhận hai invariant cạnh tranh quan trọng: hai lệnh rút đồng thời không cùng thất bại do lockstep contention, và hai request commit cùng transfer trả cùng transaction thay vì rò `ABORTED` thành HTTP 500. Worker dùng bounded exponential backoff + jitter, sau xung đột đọc lại state server-authoritative và vẫn giữ giới hạn retry.

## Trust boundary

1. Android chỉ gửi lựa chọn; Worker định giá lại và tạo order.
2. Cả TNBANK và VNPay đều phải consume OTP trước debit/phát Payment URL.
3. Secret VNPay chỉ nằm trong Worker secret; không đặt trong `local.properties`, APK, Git hoặc response API.
4. Return URL không cập nhật trạng thái. IPN hợp lệ là nguồn chính; QueryDR có chữ ký là đường reconcile.
5. VNPay không debit `bankAccounts`; thanh toán nội bộ mới ghi double-entry ledger.
6. Giao dịch từ 10 triệu phải có OTP proof và face proof cùng binding; cả hai được consume atomically khi debit hoặc phát hành VNPay URL.

## Cấu hình Staging còn phải thực hiện

```powershell
cd functions
npx wrangler secret put VNPAY_TMN_CODE --env staging
npx wrangler secret put VNPAY_HASH_SECRET --env staging
npx wrangler deploy --env staging
```

Trong portal merchant Sandbox, đăng ký HTTPS endpoint của Worker Staging:

- IPN: `https://<staging-worker>/v1/payments/vnpay/ipn`
- Return: `https://<staging-worker>/v1/payments/vnpay/return`

Sau cấu hình phải lưu evidence cho: success, user cancel/fail, pending rồi QueryDR, duplicate IPN, forged signature, wrong amount và mở lại app. Không ghi terminal code/hash secret vào screenshot hoặc log.

## Manual acceptance còn mở

- [ ] Chạy đủ sáu flow trên AVD bằng account customer thật và kiểm tra receipt/history.
- [ ] Hai user giữ cùng một ghế: chỉ một hold thành công; hết TTL ghế chọn lại được.
- [ ] VNPay Staging success/fail/cancel/pending/QueryDR và callback replay/forged đều cho kết quả đúng.
- [ ] 320dp, 360dp, tablet, font 130%/200%, light/dark, TalkBack, keyboard/inset.
- [x] Nối OTP → active-liveness → face match cho utility order từ 10 triệu; automated emulator evidence đã đạt.
- [ ] Hoàn thiện P1 domain screens: flight passenger/filter, hotel date range/detail, shopping cart/inventory và ticket/voucher QR demo.

## Tài liệu giao thức đối chiếu

- VNPay Sandbox Payment Gateway v2.1.0: `https://sandbox.vnpayment.vn/apis/docs/chuyen-doi-thuat-toan/changeTypeHash.html`
- VNPay QueryDR/Refund: `https://sandbox.vnpayment.vn/apis/docs/truy-van-hoan-tien/querydr%26refund.html`
- VNPay FAQ Return/IPN và amount: `https://sandbox.vnpayment.vn/apis/docs/faqs/`
