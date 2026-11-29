# Thiết lập Cloudflare Worker Free cho TNBANK

## 1. Nguyên tắc môi trường

| Worker | Firebase project | Android variant |
|---|---|---|
| `tnbank-api-dev` | `tnbank-c223d` | debug |
| `tnbank-api-staging` | `tnbank-staging` | staging |
| `tnbank-api-production` | `tnbank-production` | release |

Workers đã deploy ngày 25/11/2026:

| Environment | URL |
|---|---|
| Development | `https://tnbank-api-dev.tnbank-mobile-2026.workers.dev` |
| Staging | `https://tnbank-api-staging.tnbank-mobile-2026.workers.dev` |
| Production | `https://tnbank-api-production.tnbank-mobile-2026.workers.dev` |

Ba endpoint `/health` đã trả HTTP 200 và đúng `FIREBASE_PROJECT_ID`; Preview URLs đã tắt.

Mỗi environment dùng service account và secrets riêng. Không lấy credential Production để chạy Development.

## 2. Tạo service account tối thiểu quyền

Trong Google Cloud Console của từng Firebase project:

1. IAM & Admin → Service Accounts → Create service account, ví dụ `tnbank-worker-dev`.
2. Gán `Firebase Authentication Admin` và `Cloud Datastore User`.
3. Tạo JSON key riêng cho Worker.
4. Lưu tạm ngoài workspace, không gửi qua chat/email và không commit.

JSON key là credential đặc quyền. Nếu lộ, disable/delete key ngay và tạo key mới.

## 3. Đăng nhập Cloudflare và đặt secrets

```powershell
cd functions
npx wrangler login

# Script kiểm tra cả Firebase project_id và service-account project_id trước khi upload.
.\scripts\set-worker-secrets.ps1 development "C:\secure\tnbank-worker-dev.json"
.\scripts\set-worker-secrets.ps1 staging "C:\secure\tnbank-worker-staging.json"
.\scripts\set-worker-secrets.ps1 production "C:\secure\tnbank-worker-production.json"
```

Script tự lấy `FIREBASE_WEB_API_KEY` từ source set Android tương ứng và dừng trước khi upload nếu JSON thuộc nhầm Firebase project. Không dùng key Development cho Staging/Production.

## 4. Deploy theo cổng chất lượng

```powershell
npm test
npm run lint
npx wrangler deploy --dry-run --env=""
npm run deploy:dev
```

Kiểm tra `https://<worker-dev-url>/health`, rồi cấu hình `local.properties`:

```properties
tnbank.apiBaseUrl.debug=https://tnbank-api-dev.<subdomain>.workers.dev
tnbank.apiBaseUrl.staging=https://tnbank-api-staging.<subdomain>.workers.dev
tnbank.apiBaseUrl.release=https://tnbank-api-production.<subdomain>.workers.dev
```

Chỉ chạy `npm run deploy:staging` và `npm run deploy:prod` sau khi environment trước đã smoke-test thành công.

## 5. Firebase Spark deploy

Spark vẫn deploy được Firestore Rules/Indexes; không deploy Functions:

```powershell
npx firebase-tools login
npx firebase-tools deploy --only firestore:rules,firestore:indexes --project dev
```

Lặp lại với `staging`, rồi `prod` sau kiểm thử.

## 6. Checklist secret

- [ ] `wrangler.toml` chỉ chứa project ID không nhạy cảm.
- [ ] Service-account JSON chỉ tồn tại ngoài repository và trong Worker Secret.
- [ ] `.dev.vars`, `.wrangler`, `service-account*.json` đều bị ignore.
- [ ] Android chỉ chứa Worker HTTPS URL và Firebase client config.
- [ ] Mỗi environment có key riêng và có kế hoạch rotate/revoke.
- [ ] Không log Authorization header, password, private key hoặc profile đầy đủ.

## 7. Workers KV Free private cho EPIC 2

Không kích hoạt R2 subscription. EPIC 2 dùng Workers KV thuộc Workers Free plan; namespace không có public URL và chỉ được truy cập qua binding `KYC_IMAGES` của Worker.

Ba namespace đã tạo:

- `tnbank-kyc-dev`
- `tnbank-kyc-staging`
- `tnbank-kyc-production`

ID namespace nằm trong `wrangler.toml` và không phải secret. Không dùng chung namespace giữa các environment.

Tạo một pepper ngẫu nhiên khác nhau cho từng environment và upload bằng `wrangler secret put OTP_PEPPER`; không ghi giá trị vào file hoặc chat:

```powershell
npx wrangler secret put OTP_PEPPER --env=""
npx wrangler secret put OTP_PEPPER --env staging
npx wrangler secret put OTP_PEPPER --env production
```

`wrangler.toml` bind `KYC_IMAGES` riêng cho ba environment. Development/Staging dùng OTP sandbox; Production đặt `OTP_DEMO_MODE=false` và không trả OTP trong response. Android nén ảnh trước upload; Worker giới hạn tối đa 5 MB, xác minh MIME/magic bytes và chỉ trả ảnh sau authorization.
