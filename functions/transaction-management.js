const REQUEST_ID = /^[A-Za-z0-9_-]{16,64}$/;
const ACCOUNT_NUMBER = /^\d{6,20}$/;
const BANK_CODE = /^[A-Z0-9]{2,12}$/;
const CURRENCY = "VND";

export const TRANSFER_LIMITS = Object.freeze({
  perTransactionMinor: 50_000_000,
  dailyMinor: 100_000_000,
});

export const DEMO_INTERBANK_DIRECTORY = Object.freeze({
  "VCB:001234567890": "NGUYEN VAN AN",
  "ACB:123456789": "TRAN THI BINH",
  "BIDV:9876543210": "LE MINH KHANG",
  "CTG:102030405060": "PHAM THU TRANG",
  "MB:999888777666": "DO MINH QUAN",
  "TCB:190345678901": "NGUYEN HOANG NAM",
  "VPB:6868686868": "TRAN NGOC MAI",
  "TPB:12345678901": "LE GIA HUY",
  "STB:020304050607": "VO THI THANH",
  "HDB:112233445566": "BUI QUANG ANH",
  "VIB:998877665544": "PHAN MINH THU",
  "SHB:556677889900": "DANG HAI YEN",
  "MSB:123450987654": "HOANG DUC LONG",
  "OCB:246813579024": "TRINH KHANH LINH",
  "SEAB:135792468013": "NGO TUAN KIET",
});

export function maskAccountNumber(value) {
  const account = String(value || "").replace(/\s+/g, "");
  if (account.length <= 4) return account;
  return `${"•".repeat(Math.max(4, account.length - 4))}${account.slice(-4)}`;
}

export function validateTransferInput(data, limits = TRANSFER_LIMITS) {
  const requestId = String(data && data.requestId || "").trim();
  if (!REQUEST_ID.test(requestId)) throw new Error("requestId is invalid");
  const kind = String(data && data.kind || "").trim().toUpperCase();
  if (!["INTERNAL", "INTERBANK"].includes(kind)) throw new Error("transfer kind is invalid");
  const sourceAccountId = String(data && data.sourceAccountId || "").trim();
  if (!sourceAccountId || sourceAccountId.length > 128) throw new Error("source account is invalid");
  const destinationAccountNumber = String(data && data.destinationAccountNumber || "")
      .replace(/\s+/g, "");
  if (!ACCOUNT_NUMBER.test(destinationAccountNumber)) throw new Error("destination account is invalid");
  const bankCode = kind === "INTERNAL" ? "TNBANK" :
    String(data && data.bankCode || "").trim().toUpperCase();
  if (!BANK_CODE.test(bankCode) || (kind === "INTERBANK" && bankCode === "TNBANK")) {
    throw new Error("bank code is invalid");
  }
  const amountMinor = Number(data && data.amountMinor);
  if (!Number.isSafeInteger(amountMinor) || amountMinor <= 0) throw new Error("amount is invalid");
  if (amountMinor > limits.perTransactionMinor) throw new Error("amount exceeds per-transaction limit");
  const currency = String(data && data.currency || CURRENCY).trim().toUpperCase();
  if (currency !== CURRENCY) throw new Error("only VND is supported");
  const note = String(data && data.note || "").trim();
  if (note.length > 140) throw new Error("note is too long");
  return {requestId, kind, sourceAccountId, destinationAccountNumber, bankCode,
    amountMinor, currency, note, saveBeneficiary: data && data.saveBeneficiary === true};
}

export function validateBeneficiaryInput(data) {
  const kind = String(data && data.kind || "").trim().toUpperCase();
  if (!["INTERNAL", "INTERBANK"].includes(kind)) throw new Error("beneficiary kind is invalid");
  const accountNumber = String(data && data.accountNumber || "").replace(/\s+/g, "");
  if (!ACCOUNT_NUMBER.test(accountNumber)) throw new Error("beneficiary account is invalid");
  const bankCode = kind === "INTERNAL" ? "TNBANK" :
    String(data && data.bankCode || "").trim().toUpperCase();
  if (!BANK_CODE.test(bankCode)) throw new Error("beneficiary bank is invalid");
  const displayName = String(data && data.displayName || "").trim();
  if (displayName.length < 2 || displayName.length > 100) throw new Error("beneficiary name is invalid");
  return {kind, accountNumber, bankCode, displayName};
}

export function transferState(value) {
  const state = String(value || "").toUpperCase();
  if (!["PENDING_2FA", "PROCESSING", "COMPLETED", "FAILED", "REVERSED"].includes(state)) {
    throw new Error("transaction state is invalid");
  }
  return state;
}

export function signedLedgerTotal(entries) {
  return entries.reduce((sum, entry) => sum +
    (entry.direction === "CREDIT" ? entry.amountMinor : -entry.amountMinor), 0);
}

function bytesToHex(bytes) {
  return [...new Uint8Array(bytes)].map((value) => value.toString(16).padStart(2, "0")).join("");
}

export async function hmacHex(secret, payload) {
  if (!secret || secret.length < 32) throw new Error("webhook secret is not configured securely");
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret),
      {name: "HMAC", hash: "SHA-256"}, false, ["sign"]);
  return bytesToHex(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(payload)));
}

export function safeEqualHex(left, right) {
  const a = String(left || "").toLowerCase();
  const b = String(right || "").toLowerCase();
  if (a.length !== b.length || !/^[0-9a-f]+$/.test(a)) return false;
  let difference = 0;
  for (let index = 0; index < a.length; index += 1) difference |= a.charCodeAt(index) ^ b.charCodeAt(index);
  return difference === 0;
}

export function validateWebhookTimestamp(value, now = Date.now()) {
  const timestamp = Number(value);
  if (!Number.isSafeInteger(timestamp) || Math.abs(now - timestamp) > 5 * 60_000) {
    throw new Error("webhook timestamp is invalid or expired");
  }
  return timestamp;
}
