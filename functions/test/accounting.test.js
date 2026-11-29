import test from "node:test";
import assert from "node:assert/strict";
import {
  calculateMonthlySavingsProfit,
  paymentsPerYear,
  utcDateKey,
  validateMoneyOperation,
  validateSavingsPolicy,
} from "../accounting.js";

test("money operation requires integer VND and enforces limits", () => {
  const valid = validateMoneyOperation({
    requestId: "account-operation-0001", amountMinor: 1_000_000, operation: "withdraw",
  });
  assert.equal(valid.operation, "WITHDRAW");
  assert.equal(valid.amountMinor, 1_000_000);
  assert.throws(() => validateMoneyOperation({
    requestId: "account-operation-0002", amountMinor: 20_000_001, operation: "WITHDRAW",
  }));
  assert.throws(() => validateMoneyOperation({
    requestId: "account-operation-0003", amountMinor: 1.5, operation: "DEPOSIT",
  }));
});

test("monthly savings profit uses basis points and rounds down", () => {
  assert.equal(calculateMonthlySavingsProfit(120_000_000, 600), 600_000);
  assert.equal(calculateMonthlySavingsProfit(1, 1), 0);
  assert.equal(calculateMonthlySavingsProfit(0, 5000), 0);
  assert.throws(() => calculateMonthlySavingsProfit(-1, 500));
});

test("savings policy and mortgage frequency validate domain boundaries", () => {
  assert.deepEqual(validateSavingsPolicy({
    requestId: "savings-policy-0001", annualInterestBps: 525, effectiveFrom: "2026-12-01",
  }), {
    requestId: "savings-policy-0001", annualInterestBps: 525, effectiveFrom: "2026-12-01",
  });
  assert.throws(() => validateSavingsPolicy({
    requestId: "savings-policy-0002", annualInterestBps: 5001, effectiveFrom: "2026-12-01",
  }));
  assert.throws(() => validateSavingsPolicy({
    requestId: "savings-policy-0003", annualInterestBps: 525, effectiveFrom: "2026-02-31",
  }));
  assert.equal(paymentsPerYear("MONTHLY"), 12);
  assert.equal(paymentsPerYear("BIWEEKLY"), 26);
  assert.equal(utcDateKey(new Date("2026-11-28T23:59:59Z")), "2026-11-28");
});
