import test from "node:test";
import assert from "node:assert/strict";
import {canonicalVnPayQuery, classifyVnPayStatus, formatVnPayDate, hmacSha512Hex, signVnPayParams,
  validateVnPayPaymentParams, vnPayQueryRequestContent, vnPayQueryResponseContent,
  vnPaySuccess} from "../vnpay.js";

test("VNPAY canonical query sorts keys and excludes checksum fields", () => {
  assert.equal(canonicalVnPayQuery({vnp_TxnRef: "order 1", vnp_Amount: 1000000,
    vnp_SecureHash: "ignored", empty: ""}), "vnp_Amount=1000000&vnp_TxnRef=order+1");
});

test("VNPAY HMAC SHA512 is deterministic", async () => {
  const first = await signVnPayParams({vnp_TxnRef: "util_12345678", vnp_Amount: "1000000"},
      "sandbox-secret-at-least-sixteen-characters");
  const second = await signVnPayParams({vnp_Amount: "1000000", vnp_TxnRef: "util_12345678"},
      "sandbox-secret-at-least-sixteen-characters");
  assert.equal(first, second);
  assert.equal(first.length, 128);
});

test("VNPAY validates v2.1 payment fields and minimum amount", () => {
  const valid = {vnp_Amount: "500000", vnp_Command: "pay", vnp_CreateDate: "20261203120000",
    vnp_CurrCode: "VND", vnp_IpAddr: "127.0.0.1", vnp_Locale: "vn", vnp_OrderInfo: "Order",
    vnp_OrderType: "other", vnp_ReturnUrl: "https://example.test/return", vnp_TmnCode: "DEMO1234",
    vnp_TxnRef: "util_12345678", vnp_Version: "2.1.0"};
  assert.equal(validateVnPayPaymentParams(valid), valid);
  assert.throws(() => validateVnPayPaymentParams({...valid, vnp_Amount: "499900"}));
});

test("VNPAY dates use the required 14 digit shape and status needs both success codes", () => {
  assert.match(formatVnPayDate(new Date("2026-12-03T05:00:00Z")), /^\d{14}$/);
  assert.equal(vnPaySuccess({vnp_ResponseCode: "00", vnp_TransactionStatus: "00"}), true);
  assert.equal(vnPaySuccess({vnp_ResponseCode: "00", vnp_TransactionStatus: "01"}), false);
});

test("VNPAY status mapping separates pending, review and plain failure", () => {
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "00", vnp_TransactionStatus: "00"}), "SUCCESS");
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "00", vnp_TransactionStatus: "01"}), "PENDING");
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "07", vnp_TransactionStatus: "07"}), "REVIEW");
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "00", vnp_TransactionStatus: "04"}), "REVIEW");
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "00", vnp_TransactionStatus: "02"}), "FAILED");
  assert.equal(classifyVnPayStatus({vnp_ResponseCode: "91"}, true), "QUERY_REJECTED");
});

test("VNPAY QueryDR uses the documented pipe-delimited field order", async () => {
  const request = {vnp_RequestId: "req1", vnp_Version: "2.1.0", vnp_Command: "querydr",
    vnp_TmnCode: "DEMO1234", vnp_TxnRef: "util_12345678", vnp_TransactionDate: "20261203120000",
    vnp_CreateDate: "20261203120500", vnp_IpAddr: "127.0.0.1", vnp_OrderInfo: "Query order"};
  assert.equal(vnPayQueryRequestContent(request),
      "req1|2.1.0|querydr|DEMO1234|util_12345678|20261203120000|20261203120500|127.0.0.1|Query order");
  const response = {vnp_ResponseId: "rsp1", vnp_Command: "querydr", vnp_ResponseCode: "00",
    vnp_Message: "Success", vnp_TmnCode: "DEMO1234", vnp_TxnRef: "util_12345678",
    vnp_Amount: "500000", vnp_TransactionStatus: "00", vnp_OrderInfo: "Query order"};
  assert.match(vnPayQueryResponseContent(response), /^rsp1\|querydr\|00\|Success\|/);
  assert.equal((await hmacSha512Hex("sandbox-secret-at-least-sixteen-characters",
      vnPayQueryResponseContent(response))).length, 128);
});
