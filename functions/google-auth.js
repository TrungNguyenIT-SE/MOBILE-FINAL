let cachedToken = null;

function base64Url(value) {
  const bytes = typeof value === "string" ? new TextEncoder().encode(value) : new Uint8Array(value);
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToBytes(pem) {
  const base64 = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const binary = atob(base64);
  return Uint8Array.from(binary, (character) => character.charCodeAt(0));
}

async function createAssertion(credentials) {
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({alg: "RS256", typ: "JWT"}));
  const claims = base64Url(JSON.stringify({
    iss: credentials.client_email,
    scope: "https://www.googleapis.com/auth/cloud-platform",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600
  }));
  const unsigned = `${header}.${claims}`;
  const key = await crypto.subtle.importKey(
      "pkcs8",
      pemToBytes(credentials.private_key),
      {name: "RSASSA-PKCS1-v1_5", hash: "SHA-256"},
      false,
      ["sign"]
  );
  const signature = await crypto.subtle.sign(
      {name: "RSASSA-PKCS1-v1_5"}, key, new TextEncoder().encode(unsigned)
  );
  return `${unsigned}.${base64Url(signature)}`;
}

export async function getGoogleAccessToken(env) {
  if (env.USE_EMULATORS === "true") return "owner";
  const now = Math.floor(Date.now() / 1000);
  if (!env.GOOGLE_SERVICE_ACCOUNT_JSON) throw new Error("Missing GOOGLE_SERVICE_ACCOUNT_JSON");
  const credentials = JSON.parse(env.GOOGLE_SERVICE_ACCOUNT_JSON);
  if (!credentials.client_email || !credentials.private_key) {
    throw new Error("Invalid GOOGLE_SERVICE_ACCOUNT_JSON");
  }
  if (cachedToken && cachedToken.clientEmail === credentials.client_email &&
      cachedToken.expiresAt > now + 60) return cachedToken.value;
  const body = new URLSearchParams({
    grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
    assertion: await createAssertion(credentials)
  });
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: {"Content-Type": "application/x-www-form-urlencoded"},
    body
  });
  const payload = await response.json();
  if (!response.ok || !payload.access_token) throw new Error("Google OAuth exchange failed");
  cachedToken = {
    value: payload.access_token,
    clientEmail: credentials.client_email,
    expiresAt: now + Number(payload.expires_in || 3600)
  };
  return cachedToken.value;
}

export function resetTokenCacheForTest() {
  cachedToken = null;
}
