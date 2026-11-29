const REQUEST_ID_PATTERN = /^[A-Za-z0-9_-]{16,64}$/;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

export function isValidIsoDate(value) {
  if (!DATE_PATTERN.test(value)) return false;
  const parsed = new Date(`${value}T00:00:00.000Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
}

export const DEFAULT_LIMITS = Object.freeze({
  maxDepositMinor: 100_000_000,
  maxWithdrawalMinor: 20_000_000,
  dailyWithdrawalMinor: 50_000_000,
});

export function validateMoneyOperation(data, limits = DEFAULT_LIMITS) {
  const requestId = String(data && data.requestId || "").trim();
  if (!REQUEST_ID_PATTERN.test(requestId)) throw new Error("requestId is invalid");
  const amountMinor = Number(data && data.amountMinor);
  if (!Number.isSafeInteger(amountMinor) || amountMinor <= 0) {
    throw new Error("amountMinor must be a positive safe integer");
  }
  const operation = String(data && data.operation || "").trim().toUpperCase();
  if (!operation || !["DEPOSIT", "WITHDRAW"].includes(operation)) {
    throw new Error("operation is invalid");
  }
  const maximum = operation === "DEPOSIT" ? limits.maxDepositMinor : limits.maxWithdrawalMinor;
  if (amountMinor > maximum) throw new Error("amountMinor exceeds the transaction limit");
  return {requestId, amountMinor, operation};
}

export function calculateMonthlySavingsProfit(balanceMinor, annualInterestBps) {
  if (!Number.isSafeInteger(balanceMinor) || balanceMinor < 0) throw new Error("balance is invalid");
  if (!Number.isSafeInteger(annualInterestBps) || annualInterestBps < 0 || annualInterestBps > 10_000) {
    throw new Error("interest rate is invalid");
  }
  return Number((BigInt(balanceMinor) * BigInt(annualInterestBps)) / 120_000n);
}

export function validateSavingsPolicy(data) {
  const requestId = String(data && data.requestId || "").trim();
  if (!REQUEST_ID_PATTERN.test(requestId)) throw new Error("requestId is invalid");
  const annualInterestBps = Number(data && data.annualInterestBps);
  if (!Number.isSafeInteger(annualInterestBps) || annualInterestBps < 0 || annualInterestBps > 5_000) {
    throw new Error("annualInterestBps must be between 0 and 5000");
  }
  const effectiveFrom = String(data && data.effectiveFrom || "").trim();
  if (!isValidIsoDate(effectiveFrom)) {
    throw new Error("effectiveFrom must use YYYY-MM-DD");
  }
  return {requestId, annualInterestBps, effectiveFrom};
}

export function paymentsPerYear(frequency) {
  if (frequency === "MONTHLY") return 12;
  if (frequency === "BIWEEKLY") return 26;
  throw new Error("mortgage payment frequency is invalid");
}

export function utcDateKey(date = new Date()) {
  return date.toISOString().slice(0, 10);
}
