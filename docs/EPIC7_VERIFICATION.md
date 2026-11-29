# EPIC 7 — AI chatbot and deep links verification

Ngày xác minh: 28/11/2026.

## Kiến trúc đã triển khai

- Android chỉ gọi authenticated TNBANK Worker; không chứa Groq/Cloudflare credential hoặc model ID.
- `GroqProvider` gọi OpenAI-compatible Chat Completions bằng model từ environment.
- `CloudflareWorkersAiProvider` gọi Workers AI OpenAI-compatible endpoint bằng Account ID và API token server-side.
- Router luôn gọi Groq trước và không gọi song song. Chỉ fallback với `429`, `498`, network/timeout và `5xx`.
- `400/401/403/404/413` hoặc thiếu cấu hình là hard error: không che bằng Cloudflare; UI vẫn nhận FAQ an toàn với diagnostic `fallbackReason`.
- `retry-after` ngắn tối đa 1 giây được retry Groq đúng một lần; thời gian dài fallback ngay.
- Circuit breaker lưu trong Firestore `systemState`, TTL 60 giây; hết TTL request mới tự probe Groq.
- Nếu cả hai provider lỗi, rule engine trả response đúng schema và không crash.

## Safety, privacy và tool

- Intent do server xác định: `TOP_UP`, `PAY_BILL`, `VIEW_MONTH_TRANSACTIONS`, `TRANSFER`, `FIND_BRANCH`, `HELP`.
- Provider không được tự tạo intent/deep link. Deep link lấy từ allowlist server.
- System prompt cấm yêu cầu OTP/credential/eKYC và cấm tạo, xác nhận, duyệt hoặc bỏ qua 2FA/role/authorization.
- Redaction xóa email, chuỗi giống số tài khoản, OTP và credential trước khi gửi provider.
- Tool giao dịch tháng chỉ query transaction có `ownerId` của token hiện tại rồi gửi số liệu tổng hợp; không gửi raw transaction.
- Metric chỉ lưu provider, latency, status, token counts và fallback reason; không lưu API key hoặc raw prompt.
- Chat sessions/messages bị Firestore Rules chặn client; cross-user history trả 404.
- Privacy notice: `docs/PRIVACY_POLICY.md`.

## Android và deep links

- Chat session trong ViewModel, message list, loading, error và retry.
- Deep links: top-up, bill, accounts/month transactions, transfer và branch map.
- Navigation component chỉ mở URI đã khai báo trong graph; các fragment đích tiếp tục kiểm tra `CUSTOMER` role.
- Chatbot chỉ điều hướng đến flow có confirmation/OTP, không có endpoint thực thi giao dịch từ chat.

## Bằng chứng

- Worker unit tests: 38/38 đạt.
- Fake-adapter coverage: Groq success, short `429` retry, hard error sau retry, `429`, `498`, network, `5xx`, auth/config hard error, Cloudflare fallback, cả hai fail và circuit reset.
- Prompt injection, redaction, unknown deep link và required intents đều có test.
- Firebase Emulator integration đạt: session/history, redaction persisted, monthly summary, deep links và cross-user denial.
- Worker ESLint đạt; Android assemble/unit/lint đạt.
- Worker + Firestore Rules deploy Dev/Staging/Production; health và unauthenticated chat smoke đạt 3/3.
- Live primary route trả `provider=GROQ`, có nội dung và không cần fallback.
- Live fallback route với circuit Groq mở trả `provider=CLOUDFLARE`, `fallbackReason=GROQ_CIRCUIT_OPEN` và có nội dung.
- Deployment sau cập nhật model: Dev `c93f6d25-43e3-4915-a316-e51b675ef6a2`, Staging `96162c38-c22c-4212-baff-582f7c1549d4`, Production `aeadefaf-bf13-4b56-97e0-f23d914df4b3`.
- GitHub Actions run #4 cho commit live-AI `8cf0cfb` xanh toàn bộ Worker/Rules/integration/Android build và artifacts.

## Live provider credentials và smoke

Ngày 29/11/2026, cả ba Worker đã có `GROQ_API_KEY` và `CLOUDFLARE_API_TOKEN`. Live provider smoke xác nhận Groq `openai/gpt-oss-20b` và Cloudflare Workers AI `@cf/google/gemma-4-26b-a4b-it` đều trả nội dung; model Cloudflare cũ `@cf/meta/llama-3.1-8b-instruct` đã bị loại bỏ và trả HTTP 410 nên không còn được sử dụng.

Cloudflare token dùng quyền giới hạn **Workers AI → Read** và **Workers AI → Edit**. Khi xoay vòng khóa, cấu hình riêng từng environment bằng các lệnh sau:

```powershell
cd functions
npx wrangler secret put GROQ_API_KEY
npx wrangler secret put CLOUDFLARE_API_TOKEN
npx wrangler secret put GROQ_API_KEY --env staging
npx wrangler secret put CLOUDFLARE_API_TOKEN --env staging
npx wrangler secret put GROQ_API_KEY --env production
npx wrangler secret put CLOUDFLARE_API_TOKEN --env production
```

Không lưu giá trị vào `wrangler.toml`, `local.properties`, APK, Git hoặc ảnh chụp báo cáo. Smoke ngày 29/11/2026 đạt:

1. Groq success → `provider=GROQ`, Cloudflare không có request.
2. Groq quota/rate limit → `provider=CLOUDFLARE`, có `fallbackReason`.
3. Circuit mở → live Cloudflare xử lý thành công; unit test xác nhận hết TTL request mới tự probe Groq.
4. Secret list của cả ba environment có đủ hai tên secret nhưng không hiển thị giá trị.
5. Health và unauthenticated chat denial đạt 3/3 sau deploy; authenticated Android/device evidence vẫn thực hiện ở regression cuối.

Tài liệu chính thức:

- https://console.groq.com/docs/openai
- https://console.groq.com/docs/rate-limits
- https://console.groq.com/docs/errors
- https://developers.cloudflare.com/workers-ai/configuration/open-ai-compatibility/
- https://developers.cloudflare.com/api/resources/ai/methods/run/
