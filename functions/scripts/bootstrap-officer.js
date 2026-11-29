import {applicationDefault, initializeApp} from "firebase-admin/app";
import {getAuth} from "firebase-admin/auth";
import {FieldValue, getFirestore} from "firebase-admin/firestore";

const email = process.argv[2];
const branchId = process.argv[3] || "HQ";
const createIfMissing = process.argv.includes("--create");
if (!email) {
  console.error("Usage: npm run bootstrap:officer -- officer@example.com [branchId]");
  process.exit(1);
}

initializeApp({credential: applicationDefault()});

async function run() {
  const auth = getAuth();
  const db = getFirestore();
  const normalizedEmail = email.trim().toLowerCase();
  let user;
  try {
    user = await auth.getUserByEmail(normalizedEmail);
  } catch (error) {
    if (!createIfMissing || error.code !== "auth/user-not-found") throw error;
    const password = process.env.TNBANK_OFFICER_PASSWORD;
    if (!password || password.length < 12) {
      throw new Error(
          "TNBANK_OFFICER_PASSWORD must contain at least 12 characters when using --create",
          {cause: error},
      );
    }
    user = await auth.createUser({
      email: normalizedEmail,
      password,
      displayName: "TNBANK Officer",
      emailVerified: true,
      disabled: false,
    });
  }
  await auth.setCustomUserClaims(user.uid, {role: "OFFICER"});
  const batch = db.batch();
  batch.set(db.collection("users").doc(user.uid), {
    uid: user.uid,
    email: user.email,
    role: "OFFICER",
    status: "ACTIVE",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }, {merge: true});
  batch.set(db.collection("officerProfiles").doc(user.uid), {
    officerId: `OFF-${user.uid.substring(0, 8).toUpperCase()}`,
    branchId,
    permissions: ["CUSTOMER_CREATE", "CUSTOMER_READ", "CUSTOMER_UPDATE", "CUSTOMER_STATUS"],
    updatedAt: FieldValue.serverTimestamp(),
  }, {merge: true});
  await batch.commit();
  console.log(`Officer bootstrapped: ${user.uid}`);
}

run().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
