# EPIC 1 — Authentication, profiles và role

## Kiến trúc không yêu cầu Firebase Blaze

```text
Android Java
  ├─ Firebase Auth SDK: login, reset password, ID token
  ├─ Firestore SDK: customer đọc/sửa dữ liệu của chính mình
  └─ HTTPS + Bearer ID token
          ↓
Cloudflare Worker Free
  ├─ xác minh ID token qua Firebase Auth REST
  ├─ kiểm tra users/{uid}: OFFICER + ACTIVE
  ├─ Google Identity Toolkit Admin REST
  └─ Firestore REST bằng service account
          ↓
Firebase Spark: Authentication + Firestore
```

Không deploy Cloud Functions. Android không chứa service-account key, Groq key hay Cloudflare token. Worker dùng hai secret riêng theo từng environment:

- `FIREBASE_WEB_API_KEY`: Web API key đúng Firebase project.
- `GOOGLE_SERVICE_ACCOUNT_JSON`: JSON của service account chuyên dụng, được lưu bằng `wrangler secret`.

## Quyết định nghiệp vụ và bảo mật

- Login bằng email/password; phone chỉ là trường profile trong EPIC 1.
- Custom claim `role` và `users/{uid}.role` phải khớp khi Android khôi phục session.
- Worker luôn xác minh ID token và document officer ACTIVE trước thao tác đặc quyền.
- Customer chỉ tự sửa `phone`, `address`; Firestore Rules deny-by-default bảo vệ trực tiếp.
- Officer không đọc/sửa customer trực tiếp bằng Firestore client; UI gọi Worker API để bắt buộc audit.
- Worker tạo Auth user độc lập nên không đổi session officer, rồi tạo CHECKING/SAVING/MORTGAGE.
- `LOCKED` chặn Firestore/session; `DISABLED` đồng thời disable Firebase Auth và thu hồi token.
- Idempotency reservation được tạo trước Auth user; request cạnh tranh không tạo user/account trùng.

## API contract

| Method | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/health` | Health check không chứa secret |
| `POST` | `/v1/customers` | Tạo Auth user, claim, profile, ba account và audit |
| `GET` | `/v1/customers/search?q=` | Tìm chính xác mã/email, trả profile/accounts và ghi audit |
| `PATCH` | `/v1/customers/{uid}/profile` | Sửa field allowlist và audit hash trước/sau |
| `PATCH` | `/v1/customers/{uid}/status` | ACTIVE/LOCKED/DISABLED, revoke token và audit |

Mọi endpoint `/v1/*` yêu cầu `Authorization: Bearer <Firebase ID token>`. Response thành công dùng `{ "data": ... }`; lỗi dùng `{ "error": { "code", "message" } }`.

## Data contract

| Collection | Document ID | Trường chính | Client write |
|---|---|---|---|
| `users` | Firebase UID | `uid`, `email`, `role`, `status`, timestamps | Không |
| `customerProfiles` | Customer UID | `customerId`, `fullName`, `dateOfBirth`, `phone`, `address`, `kycStatus` | Owner chỉ `phone/address/updatedAt` |
| `officerProfiles` | Officer UID | `officerId`, `branchId`, `permissions` | Không |
| `bankAccounts` | UUID | `ownerId`, `accountNumber`, `type`, `currency`, `status`, `balanceMinor` | Không |
| `auditLogs` | UUID | actor/action/target, before-after hash, server time | Không |
| `operationKeys` | Request UUID | actor/type/status/result/timestamps | Không |

Tiền dùng số nguyên VND; không dùng `double`. Worker tạo timestamps. Dữ liệu nhạy cảm không xuất hiện trong log.

## Local test

Node.js 22 và JDK 21:

```powershell
cd functions
npm ci
npm test
npm run lint
npm audit --omit=dev
npm run test:rules
npm run test:integration
npx wrangler deploy --dry-run --env=""
```

Debug Android mặc định gọi `http://10.0.2.2:8787`; chỉ debug network config cho phép cleartext tới emulator host. Staging/release fail-closed nếu chưa có HTTPS Worker URL.

## Deploy

Quy trình đầy đủ nằm tại `docs/CLOUDFLARE_WORKER_SETUP.md`. Thứ tự bắt buộc:

1. Development Worker + Development Firebase secrets.
2. Smoke test tạo/login customer và kiểm tra audit.
3. Staging với service account/secrets riêng.
4. Production cuối cùng; tuyệt đối không dùng chung service account JSON.

## Bootstrap officer

Tạo Email/Password user trong Firebase Console, sau đó chạy script local bằng Application Default Credentials/service account đúng project:

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\secure\tnbank-worker-dev.json"
$env:GOOGLE_CLOUD_PROJECT = "tnbank-c223d"
cd functions
npm run bootstrap:officer -- officer@example.com HQ
```

Officer phải đăng xuất/đăng nhập lại sau khi claim thay đổi. Không đặt key JSON trong workspace và không commit key.
