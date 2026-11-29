import {getGoogleAccessToken} from "./google-auth.js";

export class GoogleApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export function encodeValue(value) {
  if (value === null) return {nullValue: null};
  if (typeof value === "string") return {stringValue: value};
  if (typeof value === "boolean") return {booleanValue: value};
  if (typeof value === "number") {
    return Number.isInteger(value) ? {integerValue: String(value)} : {doubleValue: value};
  }
  if (value instanceof Date) return {timestampValue: value.toISOString()};
  if (Array.isArray(value)) return {arrayValue: {values: value.map(encodeValue)}};
  if (typeof value === "object") return {mapValue: {fields: encodeFields(value)}};
  throw new Error("Unsupported Firestore value");
}

export function encodeFields(data) {
  return Object.fromEntries(Object.entries(data).map(([key, value]) => [key, encodeValue(value)]));
}

export function decodeValue(value) {
  if (!value || "nullValue" in value) return null;
  if ("stringValue" in value) return value.stringValue;
  if ("booleanValue" in value) return value.booleanValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return Number(value.doubleValue);
  if ("timestampValue" in value) return value.timestampValue;
  if ("arrayValue" in value) return (value.arrayValue.values || []).map(decodeValue);
  if ("mapValue" in value) return decodeFields(value.mapValue.fields || {});
  return null;
}

export function decodeFields(fields = {}) {
  return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, decodeValue(value)]));
}

export function decodeDocument(document) {
  if (!document) return null;
  return {
    id: document.name.split("/").pop(),
    ...decodeFields(document.fields || {})
  };
}

function firestoreRoot(env) {
  const resource = `projects/${env.FIREBASE_PROJECT_ID}/databases/(default)`;
  if (env.FIRESTORE_BASE_URL) {
    return `${env.FIRESTORE_BASE_URL}/v1/${resource}`;
  }
  return `https://firestore.googleapis.com/v1/${resource}`;
}

async function googleRequest(env, url, options = {}) {
  const token = await getGoogleAccessToken(env);
  const headers = new Headers(options.headers || {});
  headers.set("Authorization", `Bearer ${token}`);
  if (options.body) headers.set("Content-Type", "application/json");
  const response = await fetch(url, {...options, headers});
  const payload = response.status === 204 ? null : await response.json().catch(() => null);
  if (!response.ok) {
    const apiError = payload && payload.error;
    throw new GoogleApiError(response.status, apiError && apiError.status, "Google API request failed");
  }
  return payload;
}

export function documentName(env, collection, id) {
  return `projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${collection}/${id}`;
}

function documentUrl(env, collection, id) {
  return `${firestoreRoot(env)}/documents/${collection}/${encodeURIComponent(id)}`;
}

export async function getDocument(env, collection, id) {
  try {
    const document = await googleRequest(env, documentUrl(env, collection, id));
    return decodeDocument(document);
  } catch (error) {
    if (error instanceof GoogleApiError && error.status === 404) return null;
    throw error;
  }
}

export async function createDocument(env, collection, id, data) {
  const url = `${firestoreRoot(env)}/documents/${collection}?documentId=${encodeURIComponent(id)}`;
  const document = await googleRequest(env, url, {
    method: "POST",
    body: JSON.stringify({fields: encodeFields(data)})
  });
  return decodeDocument(document);
}

export async function deleteDocument(env, collection, id) {
  return googleRequest(env, documentUrl(env, collection, id), {method: "DELETE"});
}

export async function commitWrites(env, writes, transaction = null) {
  const body = {writes};
  if (transaction) body.transaction = transaction;
  return googleRequest(env, `${firestoreRoot(env)}/documents:commit`, {
    method: "POST",
    body: JSON.stringify(body)
  });
}

export async function beginTransaction(env) {
  const response = await googleRequest(env, `${firestoreRoot(env)}/documents:beginTransaction`, {
    method: "POST",
    body: JSON.stringify({options: {readWrite: {}}})
  });
  return response.transaction;
}

export async function rollbackTransaction(env, transaction) {
  if (!transaction) return;
  await googleRequest(env, `${firestoreRoot(env)}/documents:rollback`, {
    method: "POST",
    body: JSON.stringify({transaction})
  });
}

export async function getDocumentsInTransaction(env, references, transaction) {
  const response = await googleRequest(env, `${firestoreRoot(env)}/documents:batchGet`, {
    method: "POST",
    body: JSON.stringify({documents: references, transaction})
  });
  const documents = new Map();
  for (const item of response || []) {
    const name = item.found && item.found.name || item.missing;
    if (name) documents.set(name, item.found ? decodeDocument(item.found) : null);
  }
  return documents;
}

export function createWrite(env, collection, id, data) {
  return {
    update: {name: documentName(env, collection, id), fields: encodeFields(data)},
    currentDocument: {exists: false}
  };
}

export function updateWrite(env, collection, id, data) {
  return {
    update: {name: documentName(env, collection, id), fields: encodeFields(data)},
    updateMask: {fieldPaths: Object.keys(data)},
    currentDocument: {exists: true}
  };
}

export async function queryCollection(env, collection, field, value, limit = 20) {
  const response = await googleRequest(env, `${firestoreRoot(env)}/documents:runQuery`, {
    method: "POST",
    body: JSON.stringify({
      structuredQuery: {
        from: [{collectionId: collection}],
        where: {fieldFilter: {
          field: {fieldPath: field},
          op: "EQUAL",
          value: encodeValue(value)
        }},
        limit
      }
    })
  });
  return response.filter((item) => item.document).map((item) => decodeDocument(item.document));
}

export async function runStructuredQuery(env, structuredQuery) {
  const response = await googleRequest(env, `${firestoreRoot(env)}/documents:runQuery`, {
    method: "POST",
    body: JSON.stringify({structuredQuery})
  });
  return (response || []).filter((item) => item.document)
      .map((item) => decodeDocument(item.document));
}
