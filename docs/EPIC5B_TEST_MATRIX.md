# EPIC 5B - Test matrix

| Gate | Automated evidence | Trạng thái 03/12/2026 |
|---|---|---|
| Android unit | URL allowlist, date/phone/route, payment return, model/rules | PASS trên `N:` |
| Android build/lint | `testDebugUnitTest assembleDebug lintDebug` | PASS |
| Connected UI | auth/navigation/face engine + sáu utility receipt + accessibility | PASS 10/10, AVD API 36, font 200% |
| Worker unit | pricing, catalog, money, OTP, VNPay signature/status/QueryDR | PASS 52/52 |
| Firestore Rules | guest/cross-user/direct sensitive writes | PASS 8/8 |
| Emulator integration | auth, account, transfer, OTP/face, utilities, holds, VNPay fixtures | PASS 1/1 |
| Live VNPay Staging | success/fail/cancel/IPN/QueryDR | BLOCKED: thiếu merchant secrets |
| Manual device | camera/location/TalkBack/sáu authenticated flows | OPEN |

## Bắt buộc trước Product Done

- VNPay: đúng/sai signature, merchant, amount, txnRef; duplicate IPN; Return trước/sau IPN; cancel; timeout; QueryDR.
- Expiry: hold ngắn hơn payment window; paid-but-unfulfilled; release rồi giữ lại.
- Security: thiếu/sai/hết hạn/replay OTP; high-value thiếu face; thay snapshot/payment method.
- Accounting: fail/cancel không đổi balance; internal debit/ledger đúng một lần; không double charge.
- UI: 320dp, 360dp, sw600dp; font 130%/200%; light/dark; TalkBack; keyboard/insets.
- Privacy: không secret/OTP/raw auth/CCCD thật trong APK, log, screenshot hoặc receipt.

