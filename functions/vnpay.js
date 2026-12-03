/* eslint-disable max-len */
const REQUIRED_PAYMENT_FIELDS = Object.freeze([
  "vnp_Amount", "vnp_Command", "vnp_CreateDate", "vnp_CurrCode", "vnp_IpAddr",
  "vnp_Locale", "vnp_OrderInfo", "vnp_OrderType", "vnp_ReturnUrl", "vnp_TmnCode",
  "vnp_TxnRef", "vnp_Version"
]);

export function canonicalVnPayQuery(values) {
  const entries = Object.entries(values || {})
      .filter(([key, value]) => key !== "vnp_SecureHash" && key !== "vnp_SecureHashType" &&
        value !== undefined && value !== null && String(value) !== "")
      .sort(([left], [right]) => left.localeCompare(right));
  const query = new URLSearchParams();
  for (const [key, value] of entries) query.append(key, String(value));
  return query.toString();
}

export async function hmacSha512Hex(secret, content) {
  if (!secret || String(secret).length < 16) throw new Error("VNPAY hash secret is not configured securely");
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(String(secret)),
      {name: "HMAC", hash: "SHA-512"}, false, ["sign"]);
  const digest = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(String(content)));
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

export async function signVnPayParams(values, secret) {
  return hmacSha512Hex(secret, canonicalVnPayQuery(values));
}

export function vnPayQueryRequestContent(values) {
  return ["vnp_RequestId", "vnp_Version", "vnp_Command", "vnp_TmnCode", "vnp_TxnRef",
    "vnp_TransactionDate", "vnp_CreateDate", "vnp_IpAddr", "vnp_OrderInfo"]
      .map((key) => String(values?.[key] || "")).join("|");
}

export function vnPayQueryResponseContent(values) {
  return ["vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message", "vnp_TmnCode",
    "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate", "vnp_TransactionNo",
    "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo", "vnp_PromotionCode",
    "vnp_PromotionAmount"].map((key) => String(values?.[key] || "")).join("|");
}

export function vnPayParamsFromUrl(url) {
  const parsed = url instanceof URL ? url : new URL(String(url));
  const values = {};
  for (const [key, value] of parsed.searchParams.entries()) values[key] = value;
  return values;
}

export function validateVnPayPaymentParams(values) {
  for (const key of REQUIRED_PAYMENT_FIELDS) {
    if (!String(values?.[key] || "").trim()) throw new Error(`${key} is required`);
  }
  if (values.vnp_Version !== "2.1.0" || values.vnp_Command !== "pay" || values.vnp_CurrCode !== "VND") {
    throw new Error("VNPAY payment protocol is invalid");
  }
  if (!/^\d{1,12}$/.test(String(values.vnp_Amount)) || Number(values.vnp_Amount) < 500_000) {
    throw new Error("VNPAY amount is invalid");
  }
  if (!/^[A-Za-z0-9_-]{8,100}$/.test(String(values.vnp_TxnRef))) throw new Error("VNPAY transaction reference is invalid");
  if (!/^\d{14}$/.test(String(values.vnp_CreateDate)) ||
      (values.vnp_ExpireDate && !/^\d{14}$/.test(String(values.vnp_ExpireDate)))) {
    throw new Error("VNPAY date is invalid");
  }
  return values;
}

export function formatVnPayDate(dateValue = new Date()) {
  const parts = new Intl.DateTimeFormat("en-CA", {timeZone: "Asia/Ho_Chi_Minh", year: "numeric",
    month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit", second: "2-digit",
    hour12: false}).formatToParts(dateValue).reduce((result, part) => ({...result, [part.type]: part.value}), {});
  return `${parts.year}${parts.month}${parts.day}${parts.hour}${parts.minute}${parts.second}`;
}

export function vnPaySuccess(values) {
  return String(values?.vnp_ResponseCode) === "00" && String(values?.vnp_TransactionStatus) === "00";
}

/** Keeps possibly debited or reversed transactions out of the ordinary failure path. */
export function classifyVnPayStatus(values, queryResponse = false) {
  const responseCode = String(values?.vnp_ResponseCode || "");
  const transactionStatus = String(values?.vnp_TransactionStatus || "");
  if (responseCode === "00" && ["00", "10", "20"].includes(transactionStatus)) return "SUCCESS";
  if (transactionStatus === "01") return "PENDING";
  if (responseCode === "07" || ["04", "05", "06", "07", "09"].includes(transactionStatus)) {
    return "REVIEW";
  }
  if (queryResponse && responseCode !== "00") return "QUERY_REJECTED";
  return "FAILED";
}
/* eslint-enable max-len */
