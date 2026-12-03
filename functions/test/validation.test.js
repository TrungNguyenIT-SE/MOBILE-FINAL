import test from "node:test";
import assert from "node:assert/strict";
import {
  normalizeEmail,
  normalizePhone,
  validateAdditionalAccountTypes,
  validateCustomerInput,
  validateProfilePatch,
} from "../validation.js";

test("normalizes email and E.164 phone", () => {
  assert.equal(normalizeEmail("  User@Example.COM "), "user@example.com");
  assert.equal(normalizePhone("+84 912-345-678"), "+84912345678");
});

test("validates a complete customer request", () => {
  const value = validateCustomerInput({
    requestId: "12345678-1234-1234-1234-123456789012",
    kycEnrollmentId: "11111111-1111-4111-8111-111111111111",
    email: "customer@example.com",
    temporaryPassword: "Strong#Password1",
    fullName: "Nguyen Van A",
    dateOfBirth: "2000-01-02",
    phone: "+84912345678",
    address: "01 Nguyen Hue, Ho Chi Minh City",
  });
  assert.equal(value.email, "customer@example.com");
  assert.equal(value.dateOfBirth, "2000-01-02");
});

test("always requires checking and adds only explicitly requested optional accounts", () => {
  const input = validateCustomerInput({
    requestId: "request-account-types-01",
    kycEnrollmentId: "22222222-2222-4222-8222-222222222222",
    email: "accounts@example.com",
    temporaryPassword: "StrongPassword!1",
    fullName: "Account Customer",
    dateOfBirth: "1995-06-20",
    phone: "+84911111111",
    address: "12 Nguyen Hue, Phuong Sai Gon, Thanh pho Ho Chi Minh",
    accountTypes: ["checking", "SAVING", "CHECKING"],
    initialDepositMinor: 500_000
  });
  assert.deepEqual(input.accountTypes, ["CHECKING", "SAVING"]);
  assert.equal(input.initialDepositMinor, 500_000);
  assert.throws(() => validateCustomerInput({...input, requestId: "request-account-types-02",
    temporaryPassword: "StrongPassword!1", accountTypes: []}), /accountTypes/);
  assert.throws(() => validateCustomerInput({...input, requestId: "request-account-types-03",
    temporaryPassword: "StrongPassword!1", accountTypes: ["SAVING"],
    initialDepositMinor: 0}), /mandatory CHECKING/);
});

test("additional accounts accept only one or two unique supported missing types", () => {
  assert.deepEqual(validateAdditionalAccountTypes({accountTypes: ["saving", "MORTGAGE", "SAVING"]}),
      ["SAVING", "MORTGAGE"]);
  assert.throws(() => validateAdditionalAccountTypes({accountTypes: []}), /one or two/);
  assert.throws(() => validateAdditionalAccountTypes({accountTypes: ["CHECKING", "SAVING", "MORTGAGE"]}),
      /one or two/);
  assert.throws(() => validateAdditionalAccountTypes({accountTypes: ["CRYPTO"]}), /one or two/);
});

test("rejects weak passwords and invalid profile fields", () => {
  assert.throws(() => validateCustomerInput({
    requestId: "12345678-1234-1234-1234-123456789012",
    kycEnrollmentId: "33333333-3333-4333-8333-333333333333",
    email: "customer@example.com",
    temporaryPassword: "weakpassword",
    fullName: "Nguyen Van A",
    dateOfBirth: "2000-01-02",
    phone: "+84912345678",
    address: "01 Nguyen Hue",
  }), /password policy/);
  assert.throws(() => validateProfilePatch({}), /empty/);
  assert.throws(() => normalizePhone("0912345678"), /E.164/);
  assert.throws(() => validateCustomerInput({
    requestId: "../../unsafe-operation-key",
    kycEnrollmentId: "44444444-4444-4444-8444-444444444444",
    email: "customer@example.com",
    temporaryPassword: "Strong#Password1",
    fullName: "Nguyen Van A",
    dateOfBirth: "2000-01-02",
    phone: "+84912345678",
    address: "01 Nguyen Hue"
  }), /unsupported characters/);
  assert.throws(() => validateCustomerInput({
    requestId: "12345678-1234-1234-1234-123456789012",
    kycEnrollmentId: "55555555-5555-4555-8555-555555555555",
    email: "customer@example.com",
    temporaryPassword: "Strong#Password1",
    fullName: "Nguyen Van A",
    dateOfBirth: "2026-02-31",
    phone: "+84912345678",
    address: "01 Nguyen Hue",
  }), /calendar date/);
  assert.throws(() => validateCustomerInput({
    requestId: "12345678-1234-1234-1234-123456789012",
    email: "customer@example.com",
    temporaryPassword: "Strong#Password1",
    fullName: "Nguyen Van A",
    dateOfBirth: "2000-01-02",
    phone: "+84912345678",
    address: "01 Nguyen Hue"
  }), /kycEnrollmentId/);
});
