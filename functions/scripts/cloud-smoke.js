import {randomUUID} from "node:crypto";
import {applicationDefault, deleteApp, initializeApp} from "firebase-admin/app";
import {getAuth} from "firebase-admin/auth";
import {getFirestore} from "firebase-admin/firestore";

const required = [
  "FIREBASE_WEB_API_KEY",
  "GOOGLE_CLOUD_PROJECT",
  "TNBANK_OFFICER_EMAIL",
  "TNBANK_OFFICER_PASSWORD",
  "WORKER_BASE_URL",
];
for (const name of required) {
  if (!process.env[name]) throw new Error(`Missing environment variable: ${name}`);
}

const projectId = process.env.GOOGLE_CLOUD_PROJECT;
const workerBaseUrl = process.env.WORKER_BASE_URL.replace(/\/$/, "");
const requestId = `smoke-${Date.now()}-${randomUUID()}`.substring(0, 64);
const customerEmail = `smoke-${randomUUID()}@tnbank.test`;
const customerPassword = `Smoke#${randomUUID()}Aa1`;
const app = initializeApp({credential: applicationDefault(), projectId});
const adminAuth = getAuth(app);
const db = getFirestore(app);
let customerUid = null;

async function workerRequest(path, options = {}) {
  const response = await fetch(`${workerBaseUrl}${path}`, options);
  const payload = await response.json();
  if (!response.ok) throw new Error(`Worker returned HTTP ${response.status}: ${payload.error?.code}`);
  return payload.data;
}

async function deleteQuery(query) {
  const snapshot = await query.get();
  if (snapshot.empty) return;
  const batch = db.batch();
  snapshot.docs.forEach((document) => batch.delete(document.ref));
  await batch.commit();
}

async function cleanup() {
  if (customerUid) {
    await Promise.all([
      adminAuth.deleteUser(customerUid).catch(() => undefined),
      deleteQuery(db.collection("bankAccounts").where("ownerId", "==", customerUid)),
      deleteQuery(db.collection("auditLogs").where("targetId", "==", customerUid)),
    ]);
    const batch = db.batch();
    batch.delete(db.collection("users").doc(customerUid));
    batch.delete(db.collection("customerProfiles").doc(customerUid));
    batch.delete(db.collection("operationKeys").doc(requestId));
    await batch.commit();
  } else {
    await db.collection("operationKeys").doc(requestId).delete().catch(() => undefined);
  }
}

try {
  const signInUrl = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword" +
    `?key=${process.env.FIREBASE_WEB_API_KEY}`;
  const signInResponse = await fetch(
      signInUrl,
      {
        method: "POST",
        headers: {"Content-Type": "application/json"},
        body: JSON.stringify({
          email: process.env.TNBANK_OFFICER_EMAIL,
          password: process.env.TNBANK_OFFICER_PASSWORD,
          returnSecureToken: true,
        }),
      },
  );
  const signIn = await signInResponse.json();
  if (!signInResponse.ok || !signIn.idToken) throw new Error("Officer sign-in failed");
  const authorization = {"Authorization": `Bearer ${signIn.idToken}`};
  const created = await workerRequest("/v1/customers", {
    method: "POST",
    headers: {...authorization, "Content-Type": "application/json"},
    body: JSON.stringify({
      requestId,
      email: customerEmail,
      temporaryPassword: customerPassword,
      fullName: "Cloud Smoke Customer",
      dateOfBirth: "2000-01-02",
      phone: "+84912345678",
      address: "TNBANK cloud smoke test",
    }),
  });
  customerUid = created.uid;
  const found = await workerRequest(
      `/v1/customers/search?q=${encodeURIComponent(created.customerId)}`,
      {headers: authorization},
  );
  const accountTypes = new Set(found.accounts.map((account) => account.type));
  for (const type of ["CHECKING", "SAVING", "MORTGAGE"]) {
    if (!accountTypes.has(type)) throw new Error(`Missing account type: ${type}`);
  }
  await workerRequest(`/v1/customers/${customerUid}/profile`, {
    method: "PATCH",
    headers: {...authorization, "Content-Type": "application/json"},
    body: JSON.stringify({patch: {address: "TNBANK cloud smoke updated"}}),
  });
  await workerRequest(`/v1/customers/${customerUid}/status`, {
    method: "PATCH",
    headers: {...authorization, "Content-Type": "application/json"},
    body: JSON.stringify({status: "LOCKED"}),
  });
  await workerRequest(`/v1/customers/${customerUid}/status`, {
    method: "PATCH",
    headers: {...authorization, "Content-Type": "application/json"},
    body: JSON.stringify({status: "ACTIVE"}),
  });
  await workerRequest(`/v1/customers/${customerUid}/status`, {
    method: "PATCH",
    headers: {...authorization, "Content-Type": "application/json"},
    body: JSON.stringify({status: "LOCKED"}),
  });
  const disabledSignIn = await fetch(signInUrl, {
    method: "POST",
    headers: {"Content-Type": "application/json"},
    body: JSON.stringify({
      email: customerEmail,
      password: customerPassword,
      returnSecureToken: true,
    }),
  });
  if (disabledSignIn.ok) throw new Error("Disabled customer was still able to sign in");
  console.log(JSON.stringify({projectId, result: "PASS", accounts: found.accounts.length}));
} finally {
  await cleanup();
  await deleteApp(app);
}
