import test from "node:test";
import assert from "node:assert/strict";
import {
  challengeState,
  constantTimeEqual,
  generateOtpCode,
  hashOtp,
  sanitizePurpose,
  validateOtpCode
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
  assert.throws(() => sanitizePurpose("change-role"));
});
