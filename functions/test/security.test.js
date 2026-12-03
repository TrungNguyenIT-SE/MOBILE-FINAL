import test from "node:test";
import assert from "node:assert/strict";
import {
  challengeState,
  constantTimeEqual,
  generateSmartOtpSalt,
  generateOtpCode,
  hashSmartOtpPin,
  hashOtp,
  sanitizePurpose,
  validateOtpCode,
  validateSmartOtpPin
} from "../security.js";

test("OTP generator always returns six digits", () => {
  const code = generateOtpCode((values) => { values[0] = 42; return values; });
  assert.equal(code, "000042");
  assert.equal(validateOtpCode(code), code);
  assert.throws(() => validateOtpCode("12ab56"));
});

test("OTP hash is scoped to challenge and compared without early exit", async () => {
  const pepper = "test-only-pepper-with-more-than-32-characters";
  const first = await hashOtp("challenge-a", "123456", pepper);
  const same = await hashOtp("challenge-a", "123456", pepper);
  const other = await hashOtp("challenge-b", "123456", pepper);
  assert.equal(constantTimeEqual(first, same), true);
  assert.equal(constantTimeEqual(first, other), false);
  assert.equal(constantTimeEqual(first, first.slice(1)), false);
});

test("challenge state enforces expiry, attempt lockout and replay", () => {
  const base = {status: "PENDING", expiresAt: "2030-01-01T00:00:00.000Z", attemptsRemaining: 5};
  assert.equal(challengeState(base, Date.parse("2029-01-01T00:00:00.000Z")), "PENDING");
  assert.equal(challengeState(base, Date.parse("2031-01-01T00:00:00.000Z")), "EXPIRED");
  assert.equal(challengeState({...base, attemptsRemaining: 0}), "LOCKED");
  assert.equal(challengeState({...base, status: "VERIFIED"}), "VERIFIED");
});

test("only allowlisted OTP purposes are accepted", () => {
  assert.equal(sanitizePurpose("transfer"), "TRANSFER");
  assert.equal(sanitizePurpose("open_account"), "OPEN_ACCOUNT");
  assert.throws(() => sanitizePurpose("change-role"));
});

test("Smart OTP PIN rejects guessable values and hashes with owner and salt scope", async () => {
  const pepper = "test-only-pepper-with-more-than-32-characters";
  assert.equal(validateSmartOtpPin("482951"), "482951");
  assert.throws(() => validateSmartOtpPin("111111"));
  assert.throws(() => validateSmartOtpPin("123456"));
  const salt = generateSmartOtpSalt((bytes) => { bytes.fill(7); return bytes; });
  assert.match(salt, /^[a-f0-9]{32}$/);
  const first = await hashSmartOtpPin("customer-a", "482951", salt, pepper);
  const same = await hashSmartOtpPin("customer-a", "482951", salt, pepper);
  const otherOwner = await hashSmartOtpPin("customer-b", "482951", salt, pepper);
  assert.equal(constantTimeEqual(first, same), true);
  assert.equal(constantTimeEqual(first, otherOwner), false);
});
