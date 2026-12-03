import fs from "node:fs";
import test from "node:test";
import assert from "node:assert/strict";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  serverTimestamp,
  setDoc,
  updateDoc,
} from "firebase/firestore";

let environment;

test.before(async () => {
  const rules = fs.readFileSync(new URL("../../firestore.rules", import.meta.url), "utf8");
  environment = await initializeTestEnvironment({
    projectId: "demo-tnbank",
    firestore: {rules, host: "127.0.0.1", port: 8080},
  });
});

test.beforeEach(async () => {
  await environment.clearFirestore();
  await environment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users/customer-a"), {
      uid: "customer-a", email: "a@example.com", role: "CUSTOMER", status: "ACTIVE",
    });
    await setDoc(doc(db, "users/customer-b"), {
      uid: "customer-b", email: "b@example.com", role: "CUSTOMER", status: "ACTIVE",
    });
    await setDoc(doc(db, "users/officer-a"), {
      uid: "officer-a", email: "officer@example.com", role: "OFFICER", status: "ACTIVE",
    });
    await setDoc(doc(db, "customerProfiles/customer-a"), {
      customerId: "CUS-A", fullName: "Customer A", dateOfBirth: "2000-01-01",
      phone: "+84911111111", address: "Address A", kycStatus: "NOT_SUBMITTED",
    });
    await setDoc(doc(db, "customerProfiles/customer-b"), {
      customerId: "CUS-B", fullName: "Customer B", dateOfBirth: "2000-01-01",
      phone: "+84922222222", address: "Address B", kycStatus: "NOT_SUBMITTED",
    });
    await setDoc(doc(db, "bankAccounts/account-a"), {
      ownerId: "customer-a", type: "CHECKING", balanceMinor: 0,
    });
  });
});

test.after(async () => {
  if (environment) await environment.cleanup();
});

function customerDb(uid) {
  return environment.authenticatedContext(uid, {role: "CUSTOMER"}).firestore();
}

test("guest is denied", async () => {
  const db = environment.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(db, "customerProfiles/customer-a")));
});

test("customer can read self but cannot read another customer", async () => {
  const db = customerDb("customer-a");
  await assertSucceeds(getDoc(doc(db, "users/customer-a")));
  await assertFails(getDoc(doc(db, "users/customer-b")));
  await assertSucceeds(getDoc(doc(db, "customerProfiles/customer-a")));
  await assertFails(getDoc(doc(db, "customerProfiles/customer-b")));
});

test("customer can update only phone and address", async () => {
  const db = customerDb("customer-a");
  await assertSucceeds(updateDoc(doc(db, "customerProfiles/customer-a"), {
    phone: "+84933333333", address: "New safe address", updatedAt: serverTimestamp(),
  }));
  await assertFails(updateDoc(doc(db, "customerProfiles/customer-a"), {
    fullName: "Escalated name", updatedAt: serverTimestamp(),
  }));
});

test("customer cannot change role or account balance", async () => {
  const db = customerDb("customer-a");
  await assertFails(updateDoc(doc(db, "users/customer-a"), {role: "OFFICER"}));
  await assertFails(updateDoc(doc(db, "bankAccounts/account-a"), {balanceMinor: 999999}));
});

test("officer direct profile access and client audit writes are denied", async () => {
  const db = environment.authenticatedContext("officer-a", {role: "OFFICER"}).firestore();
  await assertFails(getDoc(doc(db, "customerProfiles/customer-a")));
  await assertFails(setDoc(doc(db, "auditLogs/fake"), {actorId: "officer-a"}));
});

test("locked customer loses access immediately", async () => {
  await environment.withSecurityRulesDisabled(async (context) => {
    await updateDoc(doc(context.firestore(), "users/customer-a"), {status: "LOCKED"});
  });
  await assertFails(getDoc(doc(customerDb("customer-a"), "customerProfiles/customer-a")));
  assert.ok(true);
});

test("customer awaiting initial password change cannot access profile data", async () => {
  await environment.withSecurityRulesDisabled(async (context) => {
    await updateDoc(doc(context.firestore(), "users/customer-a"), {mustChangePassword: true});
  });
  const db = customerDb("customer-a");
  await assertSucceeds(getDoc(doc(db, "users/customer-a")));
  await assertFails(getDoc(doc(db, "customerProfiles/customer-a")));
});

test("security, ledger, order, payment and hold collections deny every client role", async () => {
  const customer = customerDb("customer-a");
  const officer = environment.authenticatedContext("officer-a", {role: "OFFICER"}).firestore();
  for (const path of [
    "kycSubmissions/submission-a",
    "authChallenges/challenge-a",
    "challengeConsumptions/challenge-a",
    "otpRateLimits/customer-a",
    "smartOtpCredentials/customer-a",
    "biometricCredentials/key-a",
    "biometricChallenges/challenge-biometric-a",
    "transferOtpProofs/proof-a",
    "faceVerifications/proof-a",
    "faceTemplates/customer-a",
    "kycEnrollments/enrollment-a",
    "transactions/transaction-a",
    "ledgerEntries/entry-a",
    "savingsPolicies/policy-a",
    "mortgageSchedules/schedule-a",
    "utilityOrders/order-a",
    "paymentIntents/payment-a",
    "paymentEvents/event-a",
    "seatHolds/hold-a",
    "movieSeatLocks/lock-a",
    "bookingHolds/hold-a",
    "inventoryHolds/hold-a",
    "flightInventoryLocks/lock-a",
    "roomNightLocks/lock-a",
    "inventoryUnitLocks/lock-a",
    "utilityOrderEvents/event-a",
    "utilityUniqueReferences/reference-a",
  ]) {
    await assertFails(getDoc(doc(customer, path)));
    await assertFails(getDoc(doc(officer, path)));
    await assertFails(setDoc(doc(customer, path), {ownerId: "customer-a"}));
  }
});
