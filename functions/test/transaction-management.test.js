import test from "node:test";
import assert from "node:assert/strict";
import {
  DEMO_INTERBANK_DIRECTORY,
  hmacHex,
  maskAccountNumber,
  safeEqualHex,
  signedLedgerTotal,
  transferState,
  validateTransferInput,
  validateWebhookTimestamp,
} from "../transaction-management.js";

test("linked interbank demo directory covers major Vietnamese banks", () => {
  for (const code of ["VCB", "BIDV", "ACB", "CTG", "MB", "TCB", "VPB", "TPB",
    "STB", "HDB", "VIB", "SHB", "MSB", "OCB", "SEAB"]) {
    assert.equal(Object.keys(DEMO_INTERBANK_DIRECTORY).some((key) => key.startsWith(`${code}:`)), true);
  }
});

test("transfer validation normalizes fields and applies limits", () => {
  const value = validateTransferInput({requestId: "transfer-request-0001", kind: "interbank",
    sourceAccountId: "source", destinationAccountNumber: "0012 3456 7890", bankCode: "vcb",
    amountMinor: 50_000_000, currency: "vnd", note: "  hoc phi  "});
  assert.equal(value.bankCode, "VCB");
  assert.equal(value.destinationAccountNumber, "001234567890");
  assert.equal(value.note, "hoc phi");
  assert.throws(() => validateTransferInput({...value, requestId: "transfer-request-0002",
    amountMinor: 50_000_001}));
  assert.throws(() => validateTransferInput({...value, requestId: "transfer-request-0003",
    currency: "USD"}));
});

test("account masking keeps only last four digits", () => {
  const masked = maskAccountNumber("123456789012");
  assert.equal(masked.endsWith("9012"), true);
  assert.equal(masked.includes("12345678"), false);
});

test("ledger and transaction state invariants are explicit", () => {
  assert.equal(signedLedgerTotal([
    {direction: "DEBIT", amountMinor: 2500}, {direction: "CREDIT", amountMinor: 2500}
  ]), 0);
  assert.equal(transferState("completed"), "COMPLETED");
  assert.throws(() => transferState("UNKNOWN"));
});

test("sandbox webhook signature and timestamp reject tampering and replay window", async () => {
  const secret = "test-webhook-secret-with-at-least-32-characters";
  const signature = await hmacHex(secret, "1700000000000.payload");
  assert.equal(safeEqualHex(signature, signature), true);
  assert.equal(safeEqualHex(signature, `${signature.slice(0, -1)}0`), false);
  assert.equal(validateWebhookTimestamp("1700000000000", 1700000000100), 1700000000000);
  assert.throws(() => validateWebhookTimestamp("1700000000000", 1700000600000));
});
