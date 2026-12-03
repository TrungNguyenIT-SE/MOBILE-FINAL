import test from "node:test";
import assert from "node:assert/strict";
import {BILL_PROVIDERS, UTILITY_CATALOG, buildMovieSeatCatalog, lookupDemoBill,
  quoteCatalogItem, utilityLedgerTotal, validateUtilityOrder} from "../utility-management.js";

test("utility catalog exposes every required group", () => {
  assert.ok(BILL_PROVIDERS.length >= 4);
  for (const group of ["MOBILE_TOPUP", "FLIGHT", "MOVIE", "HOTEL", "ECOMMERCE"])
    assert.ok(UTILITY_CATALOG[group].length >= 2);
});

test("mobile top-up exposes carrier-neutral fixed denominations", () => {
  assert.deepEqual(UTILITY_CATALOG.MOBILE_TOPUP.map((item) => item.priceMinor),
      [10_000, 20_000, 50_000, 100_000, 200_000, 500_000]);
  assert.equal(UTILITY_CATALOG.MOBILE_TOPUP.every((item) =>
    !/(viettel|vinaphone|mobifone)/i.test(`${item.name} ${item.provider}`)), true);
});

test("demo bill lookup is deterministic and unpaid", () => {
  const first = lookupDemoBill("EVNHCMC", "PE123456");
  assert.deepEqual(first, lookupDemoBill("EVNHCMC", "PE123456"));
  assert.equal(first.status, "UNPAID");
  assert.throws(() => lookupDemoBill("UNKNOWN", "123"));
});

test("utility order validates immutable money fields", () => {
  const order = validateUtilityOrder({requestId: "utility-order-0001", sourceAccountId: "a1",
    category: "movie", itemId: "cgv-movie-1900", targetReference: "SEATS:A1", amountMinor: 120000});
  assert.equal(order.currency, "VND");
  assert.equal(order.paymentMethod, "TNBANK_ACCOUNT");
  assert.equal(validateUtilityOrder({...order, requestId: "utility-order-0003",
    sourceAccountId: "", paymentMethod: "VNPAY"}).paymentMethod, "VNPAY");
  assert.throws(() => validateUtilityOrder({...order, requestId: "utility-order-0002", amountMinor: -1}));
});

test("domain quotes derive immutable totals from selected units", () => {
  assert.equal(quoteCatalogItem("MOVIE", "cgv-movie-1900", "SEATS:A1,A2").amountMinor, 240000);
  assert.equal(quoteCatalogItem("HOTEL", "hotel-danang-deluxe",
      "NIGHTS:3;GUESTS:2;CHECKIN:20/12/2030;CHECKOUT:23/12/2030").amountMinor, 4200000);
  assert.equal(quoteCatalogItem("ECOMMERCE", "shop-headphones", "QTY:2;DELIVERY:HOME").amountMinor, 1300000);
  assert.equal(quoteCatalogItem("FLIGHT", "vj-hcm-dad-202",
      "SGN-DAD;PASSENGERS:2;DATE:2030-12-20").amountMinor, 1980000);
  assert.throws(() => quoteCatalogItem("MOVIE", "cgv-movie-1900", "SEATS:"));
  assert.throws(() => quoteCatalogItem("HOTEL", "hotel-danang-deluxe",
      "NIGHTS:3;CHECKIN:23/12/2030;CHECKOUT:20/12/2030"));
  assert.throws(() => quoteCatalogItem("FLIGHT", "vj-hcm-dad-202",
      "SGN-SGN;PASSENGERS:2;DATE:20/12/2030"));
});

test("movie demo seat catalog is stable and exposes availability states", () => {
  const seats = buildMovieSeatCatalog("cgv-movie-1900");
  assert.equal(seats.length, 48);
  assert.ok(seats.some((seat) => seat.status === "OCCUPIED"));
  assert.ok(seats.some((seat) => seat.type === "VIP"));
  assert.ok(seats.some((seat) => seat.type === "ACCESSIBLE"));
  assert.ok(seats.some((seat) => seat.type === "COUPLE"));
  assert.deepEqual(seats, buildMovieSeatCatalog("cgv-movie-1900"));
});

test("utility double entry balances", () => {
  assert.equal(utilityLedgerTotal([{direction: "DEBIT", amountMinor: 10},
    {direction: "CREDIT", amountMinor: 10}]), 0);
});
