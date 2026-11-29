import test from "node:test";
import assert from "node:assert/strict";
import {decodeFields, documentName, encodeFields} from "../firestore-rest.js";

test("Firestore codec preserves supported domain values", () => {
  const source = {
    name: "Customer A",
    active: true,
    balanceMinor: 1200,
    tags: ["CHECKING", "SAVING"],
    metadata: {branch: "HQ"},
    nullable: null
  };
  assert.deepEqual(decodeFields(encodeFields(source)), source);
});

test("Firestore document name is a resource name, not an HTTP URL", () => {
  assert.equal(
      documentName({FIREBASE_PROJECT_ID: "demo-tnbank"}, "users", "user-a"),
      "projects/demo-tnbank/databases/(default)/documents/users/user-a"
  );
});
