const OTP_PATTERN = /^\d{6}$/;

export function validateOtpCode(value) {
  const code = String(value || "").trim();
  if (!OTP_PATTERN.test(code)) throw new Error("OTP must contain exactly 6 digits");
  return code;
}

export function generateOtpCode(randomValues = crypto.getRandomValues.bind(crypto)) {
  const values = new Uint32Array(1);
  const limit = Math.floor(0x1_0000_0000 / 1_000_000) * 1_000_000;
  do randomValues(values); while (values[0] >= limit);
  return String(values[0] % 1_000_000).padStart(6, "0");
}

export async function hashOtp(challengeId, code, pepper) {
  if (!pepper || pepper.length < 32) throw new Error("OTP_PEPPER is not configured securely");
  const material = new TextEncoder().encode(`${challengeId}:${validateOtpCode(code)}`);
  const key = await crypto.subtle.importKey(
      "raw", new TextEncoder().encode(pepper), {name: "HMAC", hash: "SHA-256"}, false, ["sign"]
  );
  const digest = await crypto.subtle.sign("HMAC", key, material);
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

export function constantTimeEqual(left, right) {
  const a = String(left || "");
  const b = String(right || "");
  let difference = a.length ^ b.length;
  const length = Math.max(a.length, b.length);
  for (let index = 0; index < length; index++) {
    difference |= (a.charCodeAt(index) || 0) ^ (b.charCodeAt(index) || 0);
  }
  return difference === 0;
}

export function challengeState(challenge, now = Date.now()) {
  if (!challenge) return "MISSING";
  if (challenge.status !== "PENDING") return challenge.status;
  if (Date.parse(challenge.expiresAt) <= now) return "EXPIRED";
  if (Number(challenge.attemptsRemaining) <= 0) return "LOCKED";
  return "PENDING";
}

export function sanitizePurpose(value) {
  const purpose = String(value || "").trim().toUpperCase();
  const allowed = ["LOGIN_STEP_UP", "TRANSFER", "UTILITY_ORDER", "PROFILE_CHANGE", "EKYC_SUBMISSION"];
  if (!allowed.includes(purpose)) {
    throw new Error("OTP purpose is invalid");
  }
  return purpose;
}
