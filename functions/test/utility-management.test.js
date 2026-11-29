import test from "node:test";
import assert from "node:assert/strict";
import {BILL_PROVIDERS, UTILITY_CATALOG, lookupDemoBill, utilityLedgerTotal,
  validateUtilityOrder} from "../utility-management.js";

test("utility catalog exposes every required group", () => {
  assert.ok(BILL_PROVIDERS.length >= 4);
  for (const group of ["MOBILE_TOPUP", "FLIGHT", "MOVIE", "HOTEL", "ECOMMERCE"])
    assert.ok(UTILITY_CATALOG[group].length >= 2);
});

test("demo bill lookup is deterministic and unpaid", () => {
  const first = lookupDemoBill("EVNHCMC", "PE123456");
  assert.deepEqual(first, lookupDemoBill("EVNHCMC", "PE123456"));
  assert.equal(first.status, "UNPAID");
  assert.throws(() => lookupDemoBill("UNKNOWN", "123"));
});

test("utility order validates immutable money fields", () => {
  const order = validateUtilityOrder({requestId: "utility-order-0001", sourceAccountId: "a1",
    category: "movie", itemId: "cgv-movie-1900", targetReference: "seat-A1", amountMinor: 120000});
  assert.equal(order.currency, "VND");
  assert.throws(() => validateUtilityOrder({...order, requestId: "utility-order-0002", amountMinor: -1}));
});

test("utility double entry balances", () => {
  assert.equal(utilityLedgerTotal([{direction: "DEBIT", amountMinor: 10},
    {direction: "CREDIT", amountMinor: 10}]), 0);
});
