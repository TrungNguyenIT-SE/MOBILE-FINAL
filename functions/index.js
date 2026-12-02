import {getGoogleAccessToken} from "./google-auth.js";
import {
  GoogleApiError,
  beginTransaction,
  commitWrites,
  createDocument,
  createWrite,
  deleteDocument,
  documentName,
  encodeValue,
  getDocument,
  getDocumentsInTransaction,
  queryCollection,
  rollbackTransaction,
  runStructuredQuery,
  updateWrite
} from "./firestore-rest.js";
import {
  normalizeEmail, validateCustomerInput, validateNewPassword, validateProfilePatch
} from "./validation.js";
import {
  challengeState,
  constantTimeEqual,
  generateSmartOtpSalt,
  generateOtpCode,
  hashSmartOtpPin,
  hashOtp,
  sanitizePurpose,
  validateOtpCode,
  validateSmartOtpPin
} from "./security.js";
import {
  DEFAULT_LIMITS,
  calculateMonthlySavingsProfit,
  isValidIsoDate,
  utcDateKey,
  validateMoneyOperation,
  validateSavingsPolicy
} from "./accounting.js";
import {
  DEMO_INTERBANK_DIRECTORY,
  TRANSFER_LIMITS,
  hmacHex,
  maskAccountNumber,
  safeEqualHex,
  validateBeneficiaryInput,
  validateTransferInput,
  validateWebhookTimestamp
} from "./transaction-management.js";
import {
  BILL_PROVIDERS,
  UTILITY_CATALOG,
  lookupDemoBill,
  validateUtilityOrder
} from "./utility-management.js";
import {
  fetchWalkingRoute,
  nearestCandidates,
  selectShortestWalkingRoute,
  validateCoordinate
} from "./navigation-management.js";
import {
  classifyIntent,
  normalizeChatResponse,
  redactSensitiveText,
  safeRuleBasedResponse,
  systemPrompt
} from "./ai-chat.js";
import {CloudflareWorkersAiProvider, GroqProvider, routeProviders} from "./ai-providers.js";

class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

function json(payload, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff"
    }
  });
}

async function readJson(request) {
  const length = Number(request.headers.get("Content-Length") || 0);
  if (length > 16_384) throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Dữ liệu gửi lên quá lớn.");
  try {
    return await request.json();
  } catch {
    throw new ApiError(400, "INVALID_JSON", "Dữ liệu JSON không hợp lệ.");
  }
}

function authBase(env) {
  return env.AUTH_BASE_URL || "https://identitytoolkit.googleapis.com";
}

async function verifyFirebaseToken(idToken, env) {
  if (!idToken) throw new ApiError(401, "UNAUTHENTICATED", "Vui lòng đăng nhập lại.");
  const response = await fetch(
      `${authBase(env)}/v1/accounts:lookup?key=${encodeURIComponent(env.FIREBASE_WEB_API_KEY)}`,
      {
        method: "POST",
        headers: {"Content-Type": "application/json"},
        body: JSON.stringify({idToken})
      }
  );
  const payload = await response.json().catch(() => ({}));
  const user = payload.users && payload.users[0];
  if (!response.ok || !user || user.disabled) {
    throw new ApiError(401, "UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
  }
  return {uid: user.localId, email: user.email || ""};
}

async function requireOfficer(request, env) {
  const actor = await requireActiveUser(request, env);
  if (actor.user.role !== "OFFICER") {
    throw new ApiError(403, "PERMISSION_DENIED", "Tài khoản officer không hoạt động.");
  }
  return actor.identity;
}

async function requireActiveUser(request, env) {
  const authorization = request.headers.get("Authorization") || "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  const identity = await verifyFirebaseToken(match && match[1], env);
  const user = await getDocument(env, "users", identity.uid);
  if (!user || user.status !== "ACTIVE" || !["CUSTOMER", "OFFICER"].includes(user.role)) {
    throw new ApiError(403, "PERMISSION_DENIED", "Tài khoản không hoạt động.");
  }
  return {identity, user};
}

async function identityAdminRequest(env, path, body) {
  const accessToken = await getGoogleAccessToken(env);
  const response = await fetch(
      `${authBase(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/${path}` +
      `?key=${encodeURIComponent(env.FIREBASE_WEB_API_KEY)}`,
      {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${accessToken}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
      }
  );
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    const rawCode = payload.error && payload.error.message || "IDENTITY_TOOLKIT_ERROR";
    if (rawCode.includes("EMAIL_EXISTS")) {
      throw new ApiError(409, "EMAIL_EXISTS", "Email đã được đăng ký.");
    }
    throw new ApiError(502, "IDENTITY_TOOLKIT_ERROR", "Không thể cập nhật Firebase Authentication.");
  }
  return payload;
}

async function createAuthUser(env, input) {
  const user = await identityAdminRequest(env, "accounts", {
    email: input.email,
    password: input.temporaryPassword,
    displayName: input.fullName,
    disabled: false,
    emailVerified: false
  });
  await identityAdminRequest(env, "accounts:update", {
    localId: user.localId,
    customAttributes: JSON.stringify({role: "CUSTOMER"})
  });
  return user.localId;
}

async function deleteAuthUser(env, uid) {
  await identityAdminRequest(env, "accounts:delete", {localId: uid});
}

async function updateAuthStatus(env, uid, disabled, revoke = false) {
  const body = {localId: uid, disableUser: disabled};
  if (revoke) body.validSince = String(Math.floor(Date.now() / 1000));
  await identityAdminRequest(env, "accounts:update", body);
}

async function sha256(value) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

async function profileHash(profile) {
  return sha256(JSON.stringify({
    fullName: profile.fullName || "",
    dateOfBirth: profile.dateOfBirth || "",
    phone: profile.phone || "",
    address: profile.address || ""
  }));
}

function randomAccountNumber() {
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return Array.from(bytes, (value) => String(value % 10)).join("");
}

function accountData(ownerId, type, now) {
  const data = {
    ownerId,
    type,
    accountNumber: randomAccountNumber(),
    currency: "VND",
    status: "ACTIVE",
    balanceMinor: 0,
    createdAt: now,
    updatedAt: now
  };
  if (type === "SAVING") data.annualInterestBps = 0;
  if (type === "MORTGAGE") {
    data.outstandingPrincipalMinor = 0;
    data.paymentFrequency = "MONTHLY";
    data.scheduledPaymentMinor = 0;
    data.nextDueDate = null;
  }
  return data;
}

async function releaseDeletedEmail(env, email, actorId) {
  const matches = await queryCollection(env, "users", "email", email, 20);
  const deleted = matches.filter((item) => item.role === "CUSTOMER" && item.status === "DELETED");
  for (const tombstone of deleted) {
    await deleteAuthUser(env, tombstone.id).catch(() => undefined);
  }
  if (!deleted.length) return;
  const now = new Date();
  const emailHash = await sha256(email);
  const writes = [];
  for (const tombstone of deleted) {
    writes.push(updateWrite(env, "users", tombstone.id, {
      email: `deleted-${tombstone.id}@tombstone.invalid`,
      deletedEmailHash: emailHash,
      emailReleasedAt: now,
      updatedAt: now
    }));
    writes.push(createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId, action: "DELETED_CUSTOMER_EMAIL_RELEASED", targetType: "CUSTOMER",
      targetId: tombstone.id, beforeHash: emailHash,
      afterHash: await sha256(`released:${tombstone.id}`), time: now
    }));
  }
  await commitWrites(env, writes);
}

function validateFaceEmbedding(value) {
  if (!Array.isArray(value) || value.length !== 128) {
    throw new ApiError(400, "INVALID_FACE_TEMPLATE", "Mẫu khuôn mặt phải có 128 chiều.");
  }
  const vector = value.map(Number);
  if (vector.some((item) => !Number.isFinite(item) || Math.abs(item) > 1.01)) {
    throw new ApiError(400, "INVALID_FACE_TEMPLATE", "Mẫu khuôn mặt chứa giá trị không hợp lệ.");
  }
  const norm = Math.sqrt(vector.reduce((sum, item) => sum + item * item, 0));
  if (norm < 0.98 || norm > 1.02) {
    throw new ApiError(400, "INVALID_FACE_TEMPLATE", "Mẫu khuôn mặt chưa được chuẩn hóa.");
  }
  return vector;
}

function faceSimilarity(left, right) {
  return left.reduce((score, value, index) => score + value * right[index], 0);
}

async function faceEmbeddingHash(embedding) {
  return sha256(embedding.map((value) => value.toFixed(7)).join(","));
}

function validateEnrollmentId(value) {
  const id = String(value || "").trim().toLowerCase();
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(id)) {
    throw new ApiError(400, "INVALID_KYC_ENROLLMENT", "Mã phiên eKYC không hợp lệ.");
  }
  return id;
}

async function uploadOfficerKycDocument(request, env, actor, enrollmentId, side) {
  const id = validateEnrollmentId(enrollmentId);
  if (!['front', 'back'].includes(side)) {
    throw new ApiError(400, "INVALID_DOCUMENT_SIDE", "Mặt CCCD không hợp lệ.");
  }
  const image = await readKycImage(request);
  const existing = await getDocument(env, "kycEnrollments", id);
  if (existing && (existing.officerId !== actor.uid || existing.status === "CONSUMED")) {
    throw new ApiError(409, "KYC_ENROLLMENT_CONFLICT", "Phiên eKYC không còn có thể chỉnh sửa.");
  }
  const key = `onboarding-kyc/${actor.uid}/${id}/cccd-${side}.${image.extension}`;
  await requireKycImages(env).put(key, image.bytes, {metadata: {contentType: image.contentType}});
  const now = new Date();
  const patch = {[side === "front" ? "documentFrontKey" : "documentBackKey"]: key,
    updatedAt: now};
  try {
    if (existing) {
      await commitWrites(env, [updateWrite(env, "kycEnrollments", id, patch)]);
    } else {
      await createDocument(env, "kycEnrollments", id, {officerId: actor.uid, status: "DRAFT",
        ...patch, createdAt: now, expiresAt: new Date(now.getTime() + 60 * 60_000)});
    }
  } catch (error) {
    await requireKycImages(env).delete(key).catch(() => undefined);
    throw error;
  }
  return {enrollmentId: id, side, uploaded: true};
}

async function registerOfficerFaceTemplate(request, env, actor, enrollmentId) {
  const id = validateEnrollmentId(enrollmentId);
  const body = await readJson(request);
  const embedding = validateFaceEmbedding(body.faceEmbedding);
  const enrollment = await getDocument(env, "kycEnrollments", id);
  if (!enrollment || enrollment.officerId !== actor.uid || enrollment.status === "CONSUMED") {
    throw new ApiError(404, "KYC_ENROLLMENT_NOT_FOUND", "Không tìm thấy phiên eKYC.");
  }
  if (!enrollment.documentFrontKey || !enrollment.documentBackKey) {
    throw new ApiError(409, "IDENTITY_DOCUMENT_REQUIRED",
        "Cần tải đủ hai mặt CCCD trước khi đăng ký khuôn mặt.");
  }
  if (Date.parse(enrollment.expiresAt) <= Date.now()) {
    throw new ApiError(409, "KYC_ENROLLMENT_EXPIRED", "Phiên eKYC đã hết hạn.");
  }
  const now = new Date();
  await commitWrites(env, [updateWrite(env, "kycEnrollments", id, {
    faceEmbedding: embedding, faceModel: "QUALCOMM_MOBILEFACENET_V067_128D",
    faceEmbeddingHash: await faceEmbeddingHash(embedding), status: "READY", updatedAt: now
  })]);
  return {enrollmentId: id, status: "READY"};
}

async function createCustomer(request, env, actor) {
  let input;
  try {
    input = validateCustomerInput(await readJson(request));
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(400, "INVALID_ARGUMENT", error.message);
  }
  const reservation = {
    actorId: actor.uid,
    type: "CREATE_CUSTOMER",
    status: "PENDING",
    email: input.email,
    createdAt: new Date()
  };
  try {
    await createDocument(env, "operationKeys", input.requestId, reservation);
  } catch (error) {
    if (!(error instanceof GoogleApiError) || error.status !== 409) throw error;
    const existing = await getDocument(env, "operationKeys", input.requestId);
    if (existing && existing.status === "COMPLETED" && existing.result) {
      return existing.result;
    }
    throw new ApiError(409, "OPERATION_IN_PROGRESS", "Yêu cầu đang được xử lý, vui lòng thử lại.");
  }

  let uid = null;
  try {
    const enrollment = await getDocument(env, "kycEnrollments", input.kycEnrollmentId);
    if (!enrollment || enrollment.officerId !== actor.uid || enrollment.status !== "READY" ||
        !enrollment.documentFrontKey || !enrollment.documentBackKey ||
        !enrollment.faceEmbedding || Date.parse(enrollment.expiresAt) <= Date.now()) {
      throw new ApiError(409, "KYC_ENROLLMENT_REQUIRED",
          "Phải tải hai mặt CCCD và đăng ký khuôn mặt trước khi tạo khách hàng.");
    }
    const faceEmbedding = validateFaceEmbedding(enrollment.faceEmbedding);
    await releaseDeletedEmail(env, input.email, actor.uid);
    uid = await createAuthUser(env, input);
    const now = new Date();
    const customerId = `CUS-${uid.substring(0, 8).toUpperCase()}`;
    const result = {uid, customerId, accountTypes: input.accountTypes,
      initialDepositMinor: input.initialDepositMinor};
    const profile = {
      customerId,
      fullName: input.fullName,
      dateOfBirth: input.dateOfBirth,
      phone: input.phone,
      address: input.address,
      kycStatus: "APPROVED",
      createdAt: now,
      updatedAt: now
    };
    const writes = [
      createWrite(env, "users", uid, {
        uid, email: input.email, role: "CUSTOMER", status: "ACTIVE",
        mustChangePassword: true, createdAt: now, updatedAt: now
      }),
      createWrite(env, "customerProfiles", uid, profile)
    ];
    const kycSubmissionId = crypto.randomUUID();
    writes.push(createWrite(env, "faceTemplates", uid, {
      ownerId: uid, embedding: faceEmbedding,
      embeddingHash: await faceEmbeddingHash(faceEmbedding),
      model: "QUALCOMM_MOBILEFACENET_V067_128D", status: "ACTIVE",
      enrolledBy: actor.uid, enrolledAt: now, updatedAt: now
    }));
    writes.push(createWrite(env, "kycSubmissions", kycSubmissionId, {
      ownerId: uid, status: "APPROVED", source: "OFFICER_COUNTER_ENROLLMENT",
      documentFrontKey: enrollment.documentFrontKey,
      documentBackKey: enrollment.documentBackKey,
      faceTemplateId: uid, submittedAt: now, reviewedAt: now,
      reviewerId: actor.uid, rejectionReason: ""
    }));
    writes.push(updateWrite(env, "kycEnrollments", input.kycEnrollmentId, {
      status: "CONSUMED", customerUid: uid, faceEmbedding: null,
      consumedAt: now, updatedAt: now
    }));
    for (const type of input.accountTypes) {
      const accountId = crypto.randomUUID();
      const account = accountData(uid, type, now);
      if (type === "CHECKING" && input.initialDepositMinor > 0) {
        const transactionId = crypto.randomUUID();
        account.balanceMinor = input.initialDepositMinor;
        writes.push(createWrite(env, "bankAccounts", accountId, account));
        writes.push(createWrite(env, "transactions", transactionId, {
          ownerId: uid,
          accountId,
          type: "DEPOSIT",
          amountMinor: input.initialDepositMinor,
          currency: "VND",
          status: "COMPLETED",
          balanceBeforeMinor: 0,
          balanceAfterMinor: input.initialDepositMinor,
          direction: "CREDIT",
          counterpartyName: "TNBANK - Nạp tiền tại quầy",
          channel: "BRANCH_COUNTER",
          performedBy: actor.uid,
          createdAt: now,
          completedAt: now
        }));
        writes.push(createWrite(env, "ledgerEntries", `${transactionId}-customer`, {
          transactionId, accountId, ownerId: uid, direction: "CREDIT",
          amountMinor: input.initialDepositMinor, createdAt: now
        }));
        writes.push(createWrite(env, "ledgerEntries", `${transactionId}-system`, {
          transactionId, accountId: "SYSTEM_CASH", ownerId: "SYSTEM", direction: "DEBIT",
          amountMinor: input.initialDepositMinor, createdAt: now
        }));
        writes.push(createWrite(env, "auditLogs", crypto.randomUUID(), {
          actorId: actor.uid,
          action: "INITIAL_COUNTER_DEPOSIT",
          targetType: "BANK_ACCOUNT",
          targetId: accountId,
          beforeHash: await sha256("0"),
          afterHash: await sha256(String(input.initialDepositMinor)),
          time: now
        }));
      } else {
        writes.push(createWrite(env, "bankAccounts", accountId, account));
      }
    }
    writes.push(createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.uid,
      action: "CUSTOMER_CREATED",
      targetType: "CUSTOMER",
      targetId: uid,
      beforeHash: null,
      afterHash: await profileHash(profile),
      time: now
    }));
    writes.push(updateWrite(env, "operationKeys", input.requestId, {
      status: "COMPLETED", result, completedAt: now
    }));
    await commitWrites(env, writes);
    return result;
  } catch (error) {
    if (uid) await deleteAuthUser(env, uid).catch(() => undefined);
    await deleteDocument(env, "operationKeys", input.requestId).catch(() => undefined);
    throw error;
  }
}

async function searchCustomer(url, env, actor) {
  const query = (url.searchParams.get("q") || "").trim();
  if (query.length < 5 || query.length > 254) {
    throw new ApiError(400, "INVALID_ARGUMENT", "Nhập chính xác mã customer hoặc email.");
  }
  let matches;
  if (query.toUpperCase().startsWith("CUS-")) {
    matches = await queryCollection(env, "customerProfiles", "customerId", query.toUpperCase(), 1);
  } else {
    let email;
    try {
      email = normalizeEmail(query);
    } catch (error) {
      throw new ApiError(400, "INVALID_ARGUMENT", error.message);
    }
    const users = await queryCollection(env, "users", "email", email, 20);
    const customer = users.find((item) => item.role === "CUSTOMER" && item.status !== "DELETED") ||
      users.find((item) => item.role === "CUSTOMER");
    if (!customer) matches = [];
    else {
      const profile = await getDocument(env, "customerProfiles", customer.id);
      matches = profile ? [profile] : [];
    }
  }
  if (!matches.length) throw new ApiError(404, "NOT_FOUND", "Không tìm thấy customer.");
  const profile = matches[0];
  const uid = profile.id;
  const [user, accounts] = await Promise.all([
    getDocument(env, "users", uid),
    queryCollection(env, "bankAccounts", "ownerId", uid, 10)
  ]);
  if (!user || user.role !== "CUSTOMER") throw new ApiError(404, "NOT_FOUND", "Không tìm thấy customer.");
  await createDocument(env, "auditLogs", crypto.randomUUID(), {
    actorId: actor.uid,
    action: "CUSTOMER_VIEWED",
    targetType: "CUSTOMER",
    targetId: uid,
    beforeHash: null,
    afterHash: null,
    time: new Date()
  });
  return {uid, user, profile, accounts};
}

async function updateCustomerProfile(request, env, actor, uid) {
  let patch;
  try {
    const body = await readJson(request);
    patch = validateProfilePatch(body.patch || body);
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(400, "INVALID_ARGUMENT", error.message);
  }
  const before = await getDocument(env, "customerProfiles", uid);
  if (!before) throw new ApiError(404, "NOT_FOUND", "Không tìm thấy customer.");
  const after = {...before, ...patch};
  delete after.id;
  const now = new Date();
  await commitWrites(env, [
    updateWrite(env, "customerProfiles", uid, {...patch, updatedAt: now}),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.uid,
      action: "CUSTOMER_PROFILE_UPDATED",
      targetType: "CUSTOMER",
      targetId: uid,
      beforeHash: await profileHash(before),
      afterHash: await profileHash(after),
      time: now
    })
  ]);
  return {uid};
}

async function setCustomerStatus(request, env, actor, uid) {
  const body = await readJson(request);
  const status = String(body.status || "").trim().toUpperCase();
  if (!["ACTIVE", "LOCKED"].includes(status)) {
    throw new ApiError(400, "INVALID_ARGUMENT", "Trạng thái customer không hợp lệ.");
  }
  const user = await getDocument(env, "users", uid);
  if (!user || user.role !== "CUSTOMER") throw new ApiError(404, "NOT_FOUND", "Không tìm thấy customer.");
  const previousStatus = user.status;
  if (!((previousStatus === "ACTIVE" && status === "LOCKED") ||
      (previousStatus === "LOCKED" && status === "ACTIVE"))) {
    throw new ApiError(409, "INVALID_STATUS_TRANSITION",
        status === "ACTIVE" ? "Chỉ tài khoản đã khóa mới có thể kích hoạt lại."
          : "Chỉ tài khoản đang hoạt động mới có thể vô hiệu hóa.");
  }
  await updateAuthStatus(env, uid, status === "LOCKED");
  try {
    const now = new Date();
    await commitWrites(env, [
      updateWrite(env, "users", uid, {status, updatedAt: now}),
      createWrite(env, "auditLogs", crypto.randomUUID(), {
        actorId: actor.uid,
        action: "CUSTOMER_STATUS_CHANGED",
        targetType: "CUSTOMER",
        targetId: uid,
        beforeHash: await sha256(previousStatus),
        afterHash: await sha256(status),
        time: now
      })
    ]);
  } catch (error) {
    await updateAuthStatus(env, uid, previousStatus === "LOCKED").catch(() => undefined);
    throw error;
  }
  await updateAuthStatus(env, uid, status === "LOCKED", true).catch(() => undefined);
  return {uid, status};
}

async function deleteCustomer(env, actor, uid) {
  const user = await getDocument(env, "users", uid);
  if (!user || user.role !== "CUSTOMER") {
    throw new ApiError(404, "NOT_FOUND", "Không tìm thấy customer.");
  }
  if (user.status === "DELETED") {
    await deleteAuthUser(env, uid).catch(() => undefined);
    return {uid, status: "DELETED"};
  }
  const accounts = await queryCollection(env, "bankAccounts", "ownerId", uid, 20);
  if (accounts.some((account) => Number(account.balanceMinor || 0) !== 0 ||
      Number(account.outstandingPrincipalMinor || 0) !== 0)) {
    throw new ApiError(409, "CUSTOMER_HAS_BALANCE",
        "Không thể xóa khi tài khoản còn số dư hoặc dư nợ.");
  }
  const now = new Date();
  const deletedEmailHash = await sha256(user.email || uid);
  const writes = [
    updateWrite(env, "users", uid, {status: "DELETED",
      email: `deleted-${uid}@tombstone.invalid`, deletedEmailHash,
      emailReleasedAt: now, deletedAt: now, updatedAt: now}),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.uid, action: "CUSTOMER_DELETED", targetType: "CUSTOMER", targetId: uid,
      beforeHash: await sha256(user.status), afterHash: await sha256("DELETED"), time: now
    })
  ];
  for (const account of accounts) {
    writes.push(updateWrite(env, "bankAccounts", account.id, {status: "CLOSED", updatedAt: now}));
  }
  await commitWrites(env, writes);
  // Financial records remain as an internal tombstone, while the identity is
  // physically removed so login behaves exactly like an unregistered account.
  await deleteAuthUser(env, uid);
  return {uid, status: "DELETED"};
}

function requireCustomerActor(actor) {
  if (actor.user.role !== "CUSTOMER") {
    throw new ApiError(403, "PERMISSION_DENIED", "Chỉ customer được truy cập tài khoản này.");
  }
}

async function getSmartOtpStatus(env, actor) {
  requireCustomerActor(actor);
  const credential = await getDocument(env, "smartOtpCredentials", actor.identity.uid);
  return {configured: Boolean(credential?.pinHash), enabled: Boolean(credential?.enabled),
    configuredAt: credential?.configuredAt || null, updatedAt: credential?.updatedAt || null};
}

async function configureSmartOtp(request, env, actor) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  let pin;
  try { pin = validateSmartOtpPin(body.pin); }
  catch (error) { throw new ApiError(400, "INVALID_SMART_OTP_PIN", error.message); }
  const salt = generateSmartOtpSalt();
  const now = new Date();
  const existing = await getDocument(env, "smartOtpCredentials", actor.identity.uid);
  const credential = {ownerId: actor.identity.uid, enabled: true, salt,
    pinHash: await hashSmartOtpPin(actor.identity.uid, pin, salt, env.OTP_PEPPER),
    failedAttempts: 0, lockedUntil: null, configuredAt: existing?.configuredAt || now, updatedAt: now};
  await commitWrites(env, [
    existing ? updateWrite(env, "smartOtpCredentials", actor.identity.uid, credential)
      : createWrite(env, "smartOtpCredentials", actor.identity.uid, credential),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.identity.uid,
      action: existing ? "SMART_OTP_PIN_CHANGED" : "SMART_OTP_PIN_CONFIGURED",
      targetType: "SECURITY_CREDENTIAL", targetId: actor.identity.uid,
      beforeHash: null, afterHash: await sha256("SMART_OTP_ENABLED"), time: now
    })
  ]);
  return {configured: true, enabled: true, configuredAt: credential.configuredAt, updatedAt: now};
}

async function setSmartOtpEnabled(request, env, actor) {
  requireCustomerActor(actor);
  const enabled = (await readJson(request)).enabled;
  if (typeof enabled !== "boolean") {
    throw new ApiError(400, "INVALID_ARGUMENT", "Trạng thái Smart OTP không hợp lệ.");
  }
  const credential = await getDocument(env, "smartOtpCredentials", actor.identity.uid);
  if (!credential?.pinHash) {
    throw new ApiError(409, "SMART_OTP_NOT_CONFIGURED",
        "Hãy cài mã PIN trước khi bật Smart OTP.");
  }
  const now = new Date();
  await commitWrites(env, [
    updateWrite(env, "smartOtpCredentials", actor.identity.uid, {enabled, updatedAt: now,
      failedAttempts: 0, lockedUntil: null}),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.identity.uid, action: enabled ? "SMART_OTP_ENABLED" : "SMART_OTP_DISABLED",
      targetType: "SECURITY_CREDENTIAL", targetId: actor.identity.uid,
      beforeHash: await sha256(String(Boolean(credential.enabled))),
      afterHash: await sha256(String(enabled)), time: now
    })
  ]);
  return {configured: true, enabled, configuredAt: credential.configuredAt, updatedAt: now};
}

async function verifySmartOtpPinForTransfer(env, actor, pin) {
  const credential = await getDocument(env, "smartOtpCredentials", actor.identity.uid);
  if (!credential?.enabled) throw new ApiError(409, "SMART_OTP_NOT_CONFIGURED",
      "Smart OTP chưa được cài hoặc đang tắt trong Cài đặt.");
  if (credential.lockedUntil && Date.parse(credential.lockedUntil) > Date.now()) {
    throw new ApiError(429, "SMART_OTP_LOCKED", "Smart OTP tạm khóa. Vui lòng thử lại sau.");
  }
  let normalized;
  try { normalized = validateSmartOtpPin(pin); }
  catch { throw new ApiError(400, "INVALID_SMART_OTP_PIN", "Mã PIN Smart OTP phải gồm 6 chữ số."); }
  const actual = await hashSmartOtpPin(actor.identity.uid, normalized, credential.salt, env.OTP_PEPPER);
  if (!constantTimeEqual(actual, credential.pinHash)) {
    const failures = Number(credential.failedAttempts || 0) + 1;
    const lockedUntil = failures >= 5 ? new Date(Date.now() + 15 * 60_000) : null;
    await commitWrites(env, [updateWrite(env, "smartOtpCredentials", actor.identity.uid, {
      failedAttempts: lockedUntil ? 0 : failures, lockedUntil, lastFailedAt: new Date()
    })]);
    throw new ApiError(lockedUntil ? 429 : 400, "SMART_OTP_INCORRECT",
        lockedUntil ? "Sai PIN 5 lần. Smart OTP đã tạm khóa 15 phút."
          : `Mã PIN Smart OTP không đúng. Còn ${5 - failures} lần thử.`);
  }
  return {credential, normalized};
}

async function verifyTransferOtpBeforeCommit(env, actor, transferId, body) {
  const challengeId = String(body.challengeId || "").trim();
  let code;
  try { code = validateOtpCode(body.code); }
  catch (error) { throw new ApiError(400, "INVALID_OTP", error.message); }
  const challenge = await getDocument(env, "authChallenges", challengeId);
  if (!challenge || challenge.ownerId !== actor.identity.uid ||
      challenge.purpose !== "TRANSFER" || challenge.targetId !== transferId) {
    throw new ApiError(403, "OTP_NOT_BOUND", "OTP không thuộc giao dịch này.");
  }
  if (challengeState(challenge) !== "PENDING") {
    throw new ApiError(409, "OTP_NOT_USABLE", "OTP đã hết hạn, bị khóa hoặc đã sử dụng.");
  }
  const actualHash = await hashOtp(challengeId, code, env.OTP_PEPPER);
  if (!constantTimeEqual(actualHash, challenge.codeHash)) {
    const remaining = Math.max(0, Number(challenge.attemptsRemaining) - 1);
    await updateWriteChallenge(env, challengeId, {attemptsRemaining: remaining,
      status: remaining === 0 ? "LOCKED" : "PENDING", lastAttemptAt: new Date()});
    throw new ApiError(400, "OTP_INCORRECT", `Mã OTP không đúng. Còn ${remaining} lần thử.`);
  }
  return {challengeId, code, challenge};
}

async function verifyTransferOtpStep(request, env, actor, transferId) {
  requireCustomerActor(actor);
  const intent = await getDocument(env, "transferIntents", transferId);
  if (!intent || intent.ownerId !== actor.identity.uid || intent.status !== "PENDING_2FA" ||
      Date.parse(intent.expiresAt) <= Date.now()) {
    throw new ApiError(404, "TRANSFER_NOT_FOUND",
        "Không tìm thấy giao dịch đang chờ xác thực.");
  }
  if (!intent.faceRequired) {
    throw new ApiError(400, "STAGED_OTP_NOT_REQUIRED",
        "Giao dịch này có thể xác nhận trực tiếp bằng OTP.");
  }
  const body = await readJson(request);
  const otp = await verifyTransferOtpBeforeCommit(env, actor, transferId, body);
  const proofId = otp.challengeId;
  const existing = await getDocument(env, "transferOtpProofs", proofId);
  if (existing) {
    if (existing.ownerId === actor.identity.uid && existing.transferId === transferId &&
        existing.status === "VERIFIED" && Date.parse(existing.expiresAt) > Date.now()) {
      return {otpProofId: proofId, status: "VERIFIED", expiresAt: existing.expiresAt};
    }
    throw new ApiError(409, "OTP_PROOF_NOT_USABLE", "Xác thực OTP không còn sử dụng được.");
  }
  const now = new Date();
  const challengeExpiry = Date.parse(otp.challenge.expiresAt);
  const expiresAt = new Date(Math.min(challengeExpiry, now.getTime() + 5 * 60_000));
  await createDocument(env, "transferOtpProofs", proofId, {
    ownerId: actor.identity.uid, transferId, challengeId: otp.challengeId,
    status: "VERIFIED", createdAt: now, expiresAt
  });
  return {otpProofId: proofId, status: "VERIFIED", expiresAt: expiresAt.toISOString()};
}

async function completeInitialPasswordChange(request, env, actor) {
  requireCustomerActor(actor);
  if (!actor.user.mustChangePassword) return {mustChangePassword: false};
  let password;
  try { password = validateNewPassword((await readJson(request)).newPassword); }
  catch (error) { throw new ApiError(400, "WEAK_PASSWORD", error.message); }
  await identityAdminRequest(env, "accounts:update", {localId: actor.identity.uid, password});
  const now = new Date();
  await commitWrites(env, [
    updateWrite(env, "users", actor.identity.uid, {mustChangePassword: false,
      passwordChangedAt: now, updatedAt: now}),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.identity.uid, action: "INITIAL_PASSWORD_CHANGED", targetType: "CUSTOMER",
      targetId: actor.identity.uid, beforeHash: await sha256("REQUIRED"),
      afterHash: await sha256("COMPLETED"), time: now
    })
  ]);
  return {mustChangePassword: false};
}

function accountLimits(env) {
  const readLimit = (name, fallback) => {
    const value = Number(env[name] || fallback);
    return Number.isSafeInteger(value) && value > 0 ? value : fallback;
  };
  return {
    maxDepositMinor: readLimit("MAX_DEPOSIT_MINOR", DEFAULT_LIMITS.maxDepositMinor),
    maxWithdrawalMinor: readLimit("MAX_WITHDRAWAL_MINOR", DEFAULT_LIMITS.maxWithdrawalMinor),
    dailyWithdrawalMinor: readLimit("DAILY_WITHDRAWAL_MINOR", DEFAULT_LIMITS.dailyWithdrawalMinor)
  };
}

async function currentSavingsPolicy(env, now = new Date()) {
  const policies = await queryCollection(env, "savingsPolicies", "active", true, 100);
  const today = utcDateKey(now);
  const effective = policies.filter((item) => item.effectiveFrom <= today)
      .sort((left, right) => right.effectiveFrom.localeCompare(left.effectiveFrom));
  return effective[0] || {
    id: "DEFAULT",
    annualInterestBps: 0,
    effectiveFrom: "1970-01-01"
  };
}

async function publicAccount(env, account, policy = null) {
  const result = {
    id: account.id,
    accountNumber: account.accountNumber || "",
    type: account.type || "",
    currency: account.currency || "VND",
    status: account.status || "",
    balanceMinor: Number(account.balanceMinor || 0)
  };
  if (account.type === "SAVING") {
    const savingsPolicy = policy || await currentSavingsPolicy(env);
    result.annualInterestBps = Number(savingsPolicy.annualInterestBps || 0);
    result.interestEffectiveFrom = savingsPolicy.effectiveFrom;
    result.estimatedMonthlyProfitMinor = calculateMonthlySavingsProfit(
        result.balanceMinor, result.annualInterestBps
    );
  }
  if (account.type === "MORTGAGE") {
    result.outstandingPrincipalMinor = Number(account.outstandingPrincipalMinor || 0);
    result.scheduledPaymentMinor = Number(account.scheduledPaymentMinor || 0);
    result.paymentFrequency = account.paymentFrequency || "MONTHLY";
    result.nextDueDate = account.nextDueDate || null;
  }
  return result;
}

async function listOwnAccounts(env, actor) {
  requireCustomerActor(actor);
  const accounts = await queryCollection(env, "bankAccounts", "ownerId", actor.identity.uid, 10);
  const needsSavings = accounts.some((item) => item.type === "SAVING");
  const policy = needsSavings ? await currentSavingsPolicy(env) : null;
  const output = [];
  for (const account of accounts) output.push(await publicAccount(env, account, policy));
  output.sort((left, right) => ["CHECKING", "SAVING", "MORTGAGE"].indexOf(left.type) -
    ["CHECKING", "SAVING", "MORTGAGE"].indexOf(right.type));
  return output;
}

async function ownedAccount(env, actor, accountId) {
  requireCustomerActor(actor);
  const account = await getDocument(env, "bankAccounts", accountId);
  if (!account || account.ownerId !== actor.identity.uid) {
    throw new ApiError(404, "ACCOUNT_NOT_FOUND", "Không tìm thấy tài khoản ngân hàng.");
  }
  return account;
}

async function getOwnAccount(env, actor, accountId) {
  return publicAccount(env, await ownedAccount(env, actor, accountId));
}

function parseHistoryDate(value, endOfDay = false) {
  if (!value) return null;
  const normalized = String(value).trim();
  if (!isValidIsoDate(normalized)) {
    throw new ApiError(400, "INVALID_DATE", "Ngày lọc phải ở dạng YYYY-MM-DD.");
  }
  const date = new Date(`${normalized}T${endOfDay ? "23:59:59.999" : "00:00:00.000"}Z`);
  if (Number.isNaN(date.getTime())) throw new ApiError(400, "INVALID_DATE", "Ngày lọc không hợp lệ.");
  return date;
}

async function listAccountTransactions(url, env, actor, accountId) {
  await ownedAccount(env, actor, accountId);
  const type = String(url.searchParams.get("type") || "ALL").trim().toUpperCase();
  const status = String(url.searchParams.get("status") || "ALL").trim().toUpperCase();
  if (!["ALL", "DEPOSIT", "WITHDRAW", "INTERNAL_TRANSFER", "INTERBANK_TRANSFER",
    "PAYMENT", "UTILITY_PAYMENT", "REVERSAL"].includes(type)) {
    throw new ApiError(400, "INVALID_FILTER", "Loại giao dịch không hợp lệ.");
  }
  if (!["ALL", "COMPLETED", "FAILED", "PENDING", "REVERSED"].includes(status)) {
    throw new ApiError(400, "INVALID_FILTER", "Trạng thái giao dịch không hợp lệ.");
  }
  const filters = [{fieldFilter: {
    field: {fieldPath: "ownerId"}, op: "EQUAL", value: encodeValue(actor.identity.uid)
  }}];
  const from = parseHistoryDate(url.searchParams.get("from"));
  const to = parseHistoryDate(url.searchParams.get("to"), true);
  const cursorValue = url.searchParams.get("cursor");
  const cursor = cursorValue ? new Date(cursorValue) : null;
  if (cursor && Number.isNaN(cursor.getTime())) {
    throw new ApiError(400, "INVALID_CURSOR", "Con trỏ phân trang không hợp lệ.");
  }
  if (from) filters.push({fieldFilter: {
    field: {fieldPath: "createdAt"}, op: "GREATER_THAN_OR_EQUAL", value: encodeValue(from)
  }});
  const upperBound = to && cursor ? new Date(Math.min(to.getTime(), cursor.getTime())) : to || cursor;
  if (upperBound) filters.push({fieldFilter: {
    field: {fieldPath: "createdAt"}, op: "LESS_THAN", value: encodeValue(upperBound)
  }});
  const raw = await runStructuredQuery(env, {
    from: [{collectionId: "transactions"}],
    where: filters.length === 1 ? filters[0] : {compositeFilter: {op: "AND", filters}},
    orderBy: [{field: {fieldPath: "createdAt"}, direction: "DESCENDING"}],
    limit: 50
  });
  const matching = [];
  let scannedIndex = -1;
  for (let index = 0; index < raw.length; index += 1) {
    scannedIndex = index;
    const item = raw[index];
    if (item.accountId === accountId && (type === "ALL" || item.type === type) &&
        (status === "ALL" || item.status === status)) matching.push(item);
    if (matching.length === 20) break;
  }
  const items = await Promise.all(matching.map(async (item) => ({
    id: item.id,
    accountId: item.accountId,
    type: item.type,
    amountMinor: Number(item.amountMinor),
    currency: item.currency,
    status: item.status,
    createdAt: item.createdAt,
    balanceAfterMinor: Number(item.balanceAfterMinor),
    direction: item.direction || (item.type === "DEPOSIT" || item.type === "REVERSAL" ? "CREDIT" : "DEBIT"),
    counterpartyName: item.counterpartyName || "",
    counterpartyAccountMasked: item.counterpartyAccountMasked || "",
    note: await transactionNoteForOwner(env, item, actor.identity.uid)
  })));
  return {
    items,
    nextCursor: scannedIndex >= 0 && (scannedIndex < raw.length - 1 || raw.length === 50) ?
      raw[scannedIndex].createdAt : null
  };
}

async function transactionNoteForOwner(env, transaction, ownerId) {
  if (transaction.note) return String(transaction.note);
  if (!transaction.transferId) return "";
  const intent = await getDocument(env, "transferIntents", transaction.transferId);
  if (!intent || (intent.ownerId !== ownerId && intent.destinationOwnerId !== ownerId)) return "";
  return String(intent.note || "");
}

function moneyResult(transactionId, accountId, operation, amountMinor, balanceMinor, createdAt) {
  return {
    transactionId,
    accountId,
    type: operation,
    amountMinor,
    balanceMinor,
    status: "COMPLETED",
    createdAt: createdAt instanceof Date ? createdAt.toISOString() : createdAt
  };
}

async function executeMoneyOperation(request, env, actor, accountId, operation) {
  requireCustomerActor(actor);
  let input;
  const limits = accountLimits(env);
  try {
    input = validateMoneyOperation({...await readJson(request), operation}, limits);
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(400, "INVALID_MONEY_OPERATION", error.message);
  }
  const accountReference = documentName(env, "bankAccounts", accountId);
  const operationReference = documentName(env, "operationKeys", input.requestId);
  for (let attempt = 0; attempt < 3; attempt++) {
    let firestoreTransaction = null;
    try {
      firestoreTransaction = await beginTransaction(env);
      const documents = await getDocumentsInTransaction(
          env, [accountReference, operationReference], firestoreTransaction
      );
      const account = documents.get(accountReference);
      const existingOperation = documents.get(operationReference);
      if (existingOperation) {
        await rollbackTransaction(env, firestoreTransaction).catch(() => undefined);
        if (existingOperation.actorId === actor.identity.uid &&
            existingOperation.accountId === accountId && existingOperation.type === operation &&
            existingOperation.result) return existingOperation.result;
        throw new ApiError(409, "IDEMPOTENCY_CONFLICT", "Mã yêu cầu đã được dùng cho thao tác khác.");
      }
      if (!account || account.ownerId !== actor.identity.uid) {
        throw new ApiError(404, "ACCOUNT_NOT_FOUND", "Không tìm thấy tài khoản ngân hàng.");
      }
      if (account.type !== "CHECKING") {
        throw new ApiError(400, "UNSUPPORTED_ACCOUNT_TYPE", "Chỉ tài khoản Checking hỗ trợ nạp/rút.");
      }
      if (account.status !== "ACTIVE") {
        throw new ApiError(409, "ACCOUNT_NOT_ACTIVE", "Tài khoản không ở trạng thái hoạt động.");
      }
      const previousBalance = Number(account.balanceMinor || 0);
      let newBalance = previousBalance + input.amountMinor;
      const today = utcDateKey();
      let dailyWithdrawalMinor = account.dailyWithdrawalDate === today
        ? Number(account.dailyWithdrawalMinor || 0) : 0;
      if (operation === "WITHDRAW") {
        newBalance = previousBalance - input.amountMinor;
        if (newBalance < 0) {
          throw new ApiError(409, "INSUFFICIENT_FUNDS", "Số dư khả dụng không đủ.");
        }
        dailyWithdrawalMinor += input.amountMinor;
        if (dailyWithdrawalMinor > limits.dailyWithdrawalMinor) {
          throw new ApiError(409, "DAILY_LIMIT_EXCEEDED", "Đã vượt hạn mức rút tiền trong ngày.");
        }
      }
      if (!Number.isSafeInteger(newBalance)) {
        throw new ApiError(409, "BALANCE_OVERFLOW", "Số dư vượt phạm vi được hỗ trợ.");
      }
      const now = new Date();
      const transactionId = crypto.randomUUID();
      const result = moneyResult(
          transactionId, accountId, operation, input.amountMinor, newBalance, now
      );
      const accountPatch = {balanceMinor: newBalance, updatedAt: now};
      if (operation === "WITHDRAW") {
        accountPatch.dailyWithdrawalDate = today;
        accountPatch.dailyWithdrawalMinor = dailyWithdrawalMinor;
      }
      const customerDirection = operation === "DEPOSIT" ? "CREDIT" : "DEBIT";
      const systemDirection = operation === "DEPOSIT" ? "DEBIT" : "CREDIT";
      const writes = [
        updateWrite(env, "bankAccounts", accountId, accountPatch),
        createWrite(env, "transactions", transactionId, {
          ownerId: actor.identity.uid,
          accountId,
          type: operation,
          amountMinor: input.amountMinor,
          currency: account.currency || "VND",
          status: "COMPLETED",
          balanceBeforeMinor: previousBalance,
          balanceAfterMinor: newBalance,
          idempotencyKey: input.requestId,
          createdAt: now,
          completedAt: now
        }),
        createWrite(env, "ledgerEntries", `${transactionId}-customer`, {
          transactionId, accountId, ownerId: actor.identity.uid,
          direction: customerDirection, amountMinor: input.amountMinor, createdAt: now
        }),
        createWrite(env, "ledgerEntries", `${transactionId}-system`, {
          transactionId, accountId: "SYSTEM_CASH", ownerId: "SYSTEM",
          direction: systemDirection, amountMinor: input.amountMinor, createdAt: now
        }),
        createWrite(env, "operationKeys", input.requestId, {
          actorId: actor.identity.uid,
          accountId,
          type: operation,
          status: "COMPLETED",
          result,
          createdAt: now,
          completedAt: now
        })
      ];
      await commitWrites(env, writes, firestoreTransaction);
      return result;
    } catch (error) {
      if (firestoreTransaction) {
        await rollbackTransaction(env, firestoreTransaction).catch(() => undefined);
      }
      if (error instanceof ApiError) throw error;
      const retryable = error instanceof GoogleApiError &&
        (error.status === 409 || error.code === "ABORTED");
      if (!retryable || attempt === 2) throw error;
    }
  }
  throw new ApiError(409, "TRANSACTION_CONTENTION", "Tài khoản đang được cập nhật, vui lòng thử lại.");
}

async function createSavingsPolicy(request, env, actor) {
  let input;
  try {
    input = validateSavingsPolicy(await readJson(request));
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(400, "INVALID_SAVINGS_POLICY", error.message);
  }
  const existing = await getDocument(env, "operationKeys", input.requestId);
  if (existing) {
    if (existing.actorId === actor.uid && existing.type === "SAVINGS_POLICY" && existing.result) {
      return existing.result;
    }
    throw new ApiError(409, "IDEMPOTENCY_CONFLICT", "Mã yêu cầu đã được dùng cho thao tác khác.");
  }
  const policyId = crypto.randomUUID();
  const now = new Date();
  const result = {policyId, ...input};
  delete result.requestId;
  try {
    await commitWrites(env, [
      createWrite(env, "savingsPolicies", policyId, {
        annualInterestBps: input.annualInterestBps,
        effectiveFrom: input.effectiveFrom,
        active: true,
        createdBy: actor.uid,
        createdAt: now
      }),
      createWrite(env, "auditLogs", crypto.randomUUID(), {
        actorId: actor.uid,
        action: "SAVINGS_POLICY_CREATED",
        targetType: "SAVINGS_POLICY",
        targetId: policyId,
        beforeHash: null,
        afterHash: await sha256(`${input.annualInterestBps}:${input.effectiveFrom}`),
        time: now
      }),
      createWrite(env, "operationKeys", input.requestId, {
        actorId: actor.uid,
        type: "SAVINGS_POLICY",
        status: "COMPLETED",
        result,
        createdAt: now,
        completedAt: now
      })
    ]);
  } catch (error) {
    if (error instanceof GoogleApiError && error.status === 409) {
      const duplicate = await getDocument(env, "operationKeys", input.requestId);
      if (duplicate && duplicate.result) return duplicate.result;
    }
    throw error;
  }
  return result;
}

function routeAccountId(pathname, suffix = "") {
  const ending = suffix ? `/${suffix}` : "";
  const match = pathname.match(new RegExp(`^/v1/accounts/([^/]+)${ending}$`));
  return match && decodeURIComponent(match[1]);
}

/* eslint-disable max-len */
function transferLimits(env) {
  const read = (name, fallback) => {
    const value = Number(env[name] || fallback);
    return Number.isSafeInteger(value) && value > 0 ? value : fallback;
  };
  return {
    perTransactionMinor: read("MAX_TRANSFER_MINOR", TRANSFER_LIMITS.perTransactionMinor),
    dailyMinor: read("DAILY_TRANSFER_MINOR", TRANSFER_LIMITS.dailyMinor)
  };
}

async function resolveTransferDestination(env, input, sourceAccountId = "") {
  if (input.kind === "INTERNAL") {
    const matches = await queryCollection(env, "bankAccounts", "accountNumber",
        input.destinationAccountNumber, 2);
    const account = matches[0];
    if (!account || account.type !== "CHECKING" || account.status !== "ACTIVE") {
      throw new ApiError(404, "DESTINATION_NOT_FOUND", "Không tìm thấy tài khoản TNBANK đang hoạt động.");
    }
    if (account.id === sourceAccountId) {
      throw new ApiError(400, "SAME_ACCOUNT", "Tài khoản nguồn và tài khoản nhận phải khác nhau.");
    }
    const profile = await getDocument(env, "customerProfiles", account.ownerId);
    return {accountId: account.id, accountNumber: account.accountNumber, bankCode: "TNBANK",
      bankName: "TNBANK", accountName: profile && profile.fullName || "TNBANK CUSTOMER",
      ownerId: account.ownerId, currency: account.currency || "VND"};
  }
  const key = `${input.bankCode}:${input.destinationAccountNumber}`;
  const accountName = DEMO_INTERBANK_DIRECTORY[key];
  if (!accountName) {
    throw new ApiError(404, "DESTINATION_NOT_FOUND", "Không tìm thấy người nhận trong danh bạ liên ngân hàng sandbox.");
  }
  return {accountId: null, accountNumber: input.destinationAccountNumber,
    bankCode: input.bankCode, bankName: input.bankCode, accountName, ownerId: null, currency: "VND"};
}

async function resolveDestination(request, env, actor) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  let input;
  try {
    input = validateTransferInput({
      requestId: "destination-lookup-0001",
      kind: body.kind,
      sourceAccountId: body.sourceAccountId || "lookup",
      // Accept the legacy Android field during the rolling client upgrade.
      destinationAccountNumber: body.destinationAccountNumber || body.accountNumber,
      bankCode: body.bankCode,
      amountMinor: 1,
      currency: "VND"
    });
  } catch (error) {
    throw new ApiError(400, "INVALID_DESTINATION", error.message);
  }
  const destination = await resolveTransferDestination(env, input, body.sourceAccountId || "");
  return {kind: input.kind, ...destination,
    maskedAccountNumber: maskAccountNumber(destination.accountNumber)};
}

async function listBeneficiaries(env, actor) {
  requireCustomerActor(actor);
  const values = await queryCollection(env, "beneficiaries", "ownerId", actor.identity.uid, 100);
  return values.sort((a, b) => String(a.displayName).localeCompare(String(b.displayName))).map((item) => ({
    id: item.id, kind: item.kind, bankCode: item.bankCode, displayName: item.displayName,
    accountNumber: item.accountNumber, maskedAccountNumber: maskAccountNumber(item.accountNumber)
  }));
}

async function saveBeneficiary(request, env, actor) {
  requireCustomerActor(actor);
  let input;
  try { input = validateBeneficiaryInput(await readJson(request)); }
  catch (error) { throw new ApiError(400, "INVALID_BENEFICIARY", error.message); }
  const destination = await resolveTransferDestination(env, {
    kind: input.kind, bankCode: input.bankCode, destinationAccountNumber: input.accountNumber
  });
  const id = (await sha256(`${actor.identity.uid}:${input.bankCode}:${input.accountNumber}`)).slice(0, 40);
  const existing = await getDocument(env, "beneficiaries", id);
  const now = new Date();
  const data = {ownerId: actor.identity.uid, kind: input.kind, bankCode: input.bankCode,
    accountNumber: input.accountNumber, displayName: destination.accountName, updatedAt: now};
  await commitWrites(env, [existing ? updateWrite(env, "beneficiaries", id, data) :
    createWrite(env, "beneficiaries", id, {...data, createdAt: now})]);
  return {id, ...data, maskedAccountNumber: maskAccountNumber(input.accountNumber)};
}

async function prepareTransfer(request, env, actor) {
  requireCustomerActor(actor);
  let input;
  try { input = validateTransferInput(await readJson(request), transferLimits(env)); }
  catch (error) { throw new ApiError(400, "INVALID_TRANSFER", error.message); }
  const existingOperation = await getDocument(env, "operationKeys", input.requestId);
  if (existingOperation) {
    if (existingOperation.actorId === actor.identity.uid && existingOperation.type === "TRANSFER_PREPARE") {
      return existingOperation.result;
    }
    throw new ApiError(409, "IDEMPOTENCY_CONFLICT", "Mã yêu cầu đã được dùng cho thao tác khác.");
  }
  const smartOtpCredential = await getDocument(env, "smartOtpCredentials", actor.identity.uid);
  const verificationMode = smartOtpCredential?.enabled ? "SMART_OTP" : "OTP";
  const source = await ownedAccount(env, actor, input.sourceAccountId);
  if (source.type !== "CHECKING" || source.status !== "ACTIVE") {
    throw new ApiError(409, "INVALID_SOURCE_ACCOUNT", "Chỉ Checking đang hoạt động được phép chuyển tiền.");
  }
  if ((source.currency || "VND") !== input.currency) {
    throw new ApiError(400, "CURRENCY_MISMATCH", "Đơn vị tiền tệ không khớp.");
  }
  if (Number(source.balanceMinor || 0) < input.amountMinor) {
    throw new ApiError(409, "INSUFFICIENT_FUNDS", "Số dư khả dụng không đủ.");
  }
  const limits = transferLimits(env);
  const today = utcDateKey();
  const used = source.dailyTransferDate === today ? Number(source.dailyTransferMinor || 0) : 0;
  if (used + input.amountMinor > limits.dailyMinor) {
    throw new ApiError(409, "DAILY_LIMIT_EXCEEDED", "Đã vượt hạn mức chuyển tiền trong ngày.");
  }
  const destination = await resolveTransferDestination(env, input, source.id);
  const now = new Date();
  const transferId = crypto.randomUUID();
  const transactionId = crypto.randomUUID();
  const expiresAt = new Date(now.getTime() + 10 * 60_000);
  const highValueThreshold = Number(env.HIGH_VALUE_THRESHOLD_MINOR || 10_000_000);
  const result = {transferId, transactionId, status: "PENDING_2FA", kind: input.kind,
    sourceAccountId: source.id, sourceMasked: maskAccountNumber(source.accountNumber),
    destinationAccountNumber: destination.accountNumber,
    destinationMasked: maskAccountNumber(destination.accountNumber),
    destinationAccountName: destination.accountName, destinationBankCode: destination.bankCode,
    amountMinor: input.amountMinor, currency: input.currency, note: input.note,
    faceRequired: input.amountMinor >= highValueThreshold, verificationMode,
    expiresAt: expiresAt.toISOString()};
  const writes = [
    createWrite(env, "transferIntents", transferId, {
      ownerId: actor.identity.uid, transactionId, kind: input.kind, sourceAccountId: source.id,
      destinationAccountId: destination.accountId, destinationOwnerId: destination.ownerId,
      destinationAccountNumber: destination.accountNumber, destinationAccountName: destination.accountName,
      destinationBankCode: destination.bankCode, amountMinor: input.amountMinor,
      currency: input.currency, note: input.note, status: "PENDING_2FA",
      faceRequired: result.faceRequired, verificationMode, createdAt: now, updatedAt: now, expiresAt
    }),
    createWrite(env, "operationKeys", input.requestId, {
      actorId: actor.identity.uid, type: "TRANSFER_PREPARE", status: "COMPLETED",
      targetId: transferId, result, createdAt: now, completedAt: now
    })
  ];
  if (input.saveBeneficiary) {
    const beneficiaryId = (await sha256(
        `${actor.identity.uid}:${destination.bankCode}:${destination.accountNumber}`)).slice(0, 40);
    const beneficiary = await getDocument(env, "beneficiaries", beneficiaryId);
    const data = {ownerId: actor.identity.uid, kind: input.kind, bankCode: destination.bankCode,
      accountNumber: destination.accountNumber, displayName: destination.accountName, updatedAt: now};
    writes.push(beneficiary ? updateWrite(env, "beneficiaries", beneficiaryId, data) :
      createWrite(env, "beneficiaries", beneficiaryId, {...data, createdAt: now}));
  }
  try { await commitWrites(env, writes); }
  catch (error) {
    if (error instanceof GoogleApiError && error.status === 409) {
      const duplicate = await getDocument(env, "operationKeys", input.requestId);
      if (duplicate && duplicate.result) return duplicate.result;
    }
    throw error;
  }
  return result;
}

function publicTransfer(intent) {
  return {transferId: intent.id, transactionId: intent.transactionId, status: intent.status,
    kind: intent.kind, sourceAccountId: intent.sourceAccountId,
    destinationAccountNumber: intent.destinationAccountNumber,
    destinationMasked: maskAccountNumber(intent.destinationAccountNumber),
    destinationAccountName: intent.destinationAccountName,
    destinationBankCode: intent.destinationBankCode, amountMinor: Number(intent.amountMinor),
    currency: intent.currency, note: intent.note || "", faceRequired: intent.faceRequired === true,
    verificationMode: intent.verificationMode === "SMART_OTP" ? "SMART_OTP" : "OTP",
    createdAt: intent.createdAt, completedAt: intent.completedAt || null,
    balanceAfterMinor: intent.balanceAfterMinor == null ? null : Number(intent.balanceAfterMinor)};
}

async function getTransfer(env, actor, transferId) {
  requireCustomerActor(actor);
  const intent = await getDocument(env, "transferIntents", transferId);
  if (!intent || intent.ownerId !== actor.identity.uid) {
    throw new ApiError(404, "TRANSFER_NOT_FOUND", "Không tìm thấy yêu cầu chuyển tiền.");
  }
  return publicTransfer(intent);
}

function decodeBase64(value, field) {
  try {
    const normalized = String(value || "").replace(/-/g, "+").replace(/_/g, "/");
    const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
    return Uint8Array.from(atob(padded), (character) => character.charCodeAt(0));
  } catch {
    throw new ApiError(400, "INVALID_BIOMETRIC_PAYLOAD", `${field} không hợp lệ.`);
  }
}

function toHex(bytes) {
  return [...bytes].map((value) => value.toString(16).padStart(2, "0")).join("");
}

function randomBase64Url(size) {
  const bytes = crypto.getRandomValues(new Uint8Array(size));
  let binary = "";
  for (const value of bytes) binary += String.fromCharCode(value);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

async function importBiometricPublicKey(encoded) {
  try {
    return await crypto.subtle.importKey("spki", encoded,
        {name: "ECDSA", namedCurve: "P-256"}, false, ["verify"]);
  } catch {
    throw new ApiError(400, "INVALID_BIOMETRIC_KEY", "Khóa sinh trắc không phải P-256 hợp lệ.");
  }
}

async function registerBiometricCredential(request, env, actor) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const keyId = String(body.keyId || "").trim().toLowerCase();
  const publicKeyText = String(body.publicKey || "").trim();
  if (!/^[a-f0-9]{64}$/.test(keyId) || publicKeyText.length < 80 || publicKeyText.length > 512) {
    throw new ApiError(400, "INVALID_BIOMETRIC_KEY", "Thông tin khóa sinh trắc không hợp lệ.");
  }
  const publicKey = decodeBase64(publicKeyText, "publicKey");
  if (publicKey.byteLength < 80 || publicKey.byteLength > 256) {
    throw new ApiError(400, "INVALID_BIOMETRIC_KEY", "Kích thước khóa sinh trắc không hợp lệ.");
  }
  await importBiometricPublicKey(publicKey);
  const calculatedId = toHex(new Uint8Array(await crypto.subtle.digest("SHA-256", publicKey)));
  if (!constantTimeEqual(calculatedId, keyId)) {
    throw new ApiError(400, "BIOMETRIC_KEY_ID_MISMATCH", "Mã khóa sinh trắc không khớp.");
  }
  const existing = await getDocument(env, "biometricCredentials", keyId);
  if (existing && (existing.ownerId !== actor.identity.uid || existing.publicKey !== publicKeyText)) {
    throw new ApiError(409, "BIOMETRIC_KEY_CONFLICT", "Khóa sinh trắc đã thuộc thiết bị khác.");
  }
  const now = new Date();
  if (!existing) {
    await createDocument(env, "biometricCredentials", keyId, {ownerId: actor.identity.uid,
      publicKey: publicKeyText, algorithm: "ECDSA_P256_SHA256", status: "ACTIVE", createdAt: now});
  }
  return {keyId, algorithm: "ECDSA_P256_SHA256", status: "ACTIVE"};
}

async function createTransferBiometricChallenge(request, env, actor, transferId) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const liveEmbedding = validateFaceEmbedding(body.faceEmbedding);
  const otpProofId = String(body.otpProofId || "").trim();
  if (!/^[0-9a-f-]{36}$/.test(otpProofId)) {
    throw new ApiError(400, "OTP_PROOF_REQUIRED",
        "Hãy xác thực Smart OTP hoặc SMS OTP trước khi quét khuôn mặt.");
  }
  const intent = await getDocument(env, "transferIntents", transferId);
  if (!intent || intent.ownerId !== actor.identity.uid || intent.status !== "PENDING_2FA") {
    throw new ApiError(404, "TRANSFER_NOT_FOUND", "Không tìm thấy yêu cầu chuyển tiền đang chờ.");
  }
  if (!intent.faceRequired) {
    throw new ApiError(400, "BIOMETRIC_NOT_REQUIRED", "Giao dịch này không yêu cầu sinh trắc.");
  }
  const otpProof = await getDocument(env, "transferOtpProofs", otpProofId);
  if (!otpProof || otpProof.ownerId !== actor.identity.uid ||
      otpProof.transferId !== transferId || otpProof.status !== "VERIFIED" ||
      Date.parse(otpProof.expiresAt) <= Date.now()) {
    throw new ApiError(409, "OTP_PROOF_INVALID",
        "Xác thực OTP đã hết hạn. Vui lòng thực hiện lại OTP trước khi quét khuôn mặt.");
  }
  const submissions = await queryCollection(env, "kycSubmissions", "ownerId", actor.identity.uid, 20);
  if (!submissions.some((item) => item.status === "APPROVED")) {
    throw new ApiError(409, "KYC_REQUIRED", "Cần eKYC được duyệt trước khi xác minh giao dịch giá trị cao.");
  }
  const registeredTemplate = await getDocument(env, "faceTemplates", actor.identity.uid);
  if (!registeredTemplate || registeredTemplate.ownerId !== actor.identity.uid ||
      registeredTemplate.status !== "ACTIVE" ||
      registeredTemplate.model !== "QUALCOMM_MOBILEFACENET_V067_128D") {
    throw new ApiError(409, "FACE_ENROLLMENT_REQUIRED",
        "Tài khoản chưa có mẫu khuôn mặt eKYC hợp lệ.");
  }
  const referenceEmbedding = validateFaceEmbedding(registeredTemplate.embedding);
  const similarity = faceSimilarity(referenceEmbedding, liveEmbedding);
  const threshold = Number(env.FACE_MATCH_THRESHOLD || 0.72);
  if (!Number.isFinite(threshold) || threshold < 0.5 || threshold > 0.95) {
    throw new Error("FACE_MATCH_THRESHOLD is invalid");
  }
  if (similarity < threshold) {
    throw new ApiError(401, "FACE_NOT_MATCHED",
        "Khuôn mặt không khớp với mẫu eKYC đã đăng ký.");
  }
  const liveEmbeddingDigest = await faceEmbeddingHash(liveEmbedding);
  const challengeId = crypto.randomUUID();
  const nonce = randomBase64Url(32);
  const message = ["TNBANK_TRANSFER_AUTH_V1", actor.identity.uid, transferId,
    challengeId, liveEmbeddingDigest, nonce].join("\n");
  const now = new Date();
  const expiresAt = new Date(now.getTime() + 2 * 60_000);
  await createDocument(env, "biometricChallenges", challengeId, {ownerId: actor.identity.uid,
    transferId, otpProofId, message, faceSimilarity: similarity, faceThreshold: threshold,
    liveEmbeddingHash: liveEmbeddingDigest, faceTemplateHash: registeredTemplate.embeddingHash,
    status: "PENDING", createdAt: now, expiresAt});
  return {challengeId, message, faceMatched: true, faceSimilarity: similarity,
    expiresAt: expiresAt.toISOString()};
}

async function verifyTransferBiometric(request, env, actor, transferId) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const challengeId = String(body.challengeId || "").trim();
  const keyId = String(body.keyId || "").trim().toLowerCase();
  const signatureText = String(body.signature || "").trim();
  if (!/^[0-9a-f-]{36}$/.test(challengeId) || !/^[a-f0-9]{64}$/.test(keyId) ||
      signatureText.length < 80 || signatureText.length > 128) {
    throw new ApiError(400, "INVALID_BIOMETRIC_PAYLOAD", "Dữ liệu xác thực sinh trắc không hợp lệ.");
  }
  let firestoreTransaction;
  try {
    firestoreTransaction = await beginTransaction(env);
    const intentReference = documentName(env, "transferIntents", transferId);
    const challengeReference = documentName(env, "biometricChallenges", challengeId);
    const credentialReference = documentName(env, "biometricCredentials", keyId);
    const documents = await getDocumentsInTransaction(env,
        [intentReference, challengeReference, credentialReference], firestoreTransaction);
    const intent = documents.get(intentReference);
    const challenge = documents.get(challengeReference);
    const credential = documents.get(credentialReference);
    if (!intent || intent.ownerId !== actor.identity.uid || intent.status !== "PENDING_2FA" ||
        !intent.faceRequired) {
      throw new ApiError(404, "TRANSFER_NOT_FOUND", "Giao dịch không còn chờ xác thực.");
    }
    if (!challenge || challenge.ownerId !== actor.identity.uid || challenge.transferId !== transferId ||
        challenge.status !== "PENDING" || Date.parse(challenge.expiresAt) <= Date.now()) {
      throw new ApiError(409, "BIOMETRIC_CHALLENGE_INVALID",
          "Thử thách sinh trắc đã dùng hoặc hết hạn.");
    }
    if (!credential || credential.ownerId !== actor.identity.uid || credential.status !== "ACTIVE") {
      throw new ApiError(409, "BIOMETRIC_CREDENTIAL_INVALID", "Khóa sinh trắc không còn hợp lệ.");
    }
    const signature = decodeBase64(signatureText, "signature");
    if (signature.byteLength !== 64) {
      throw new ApiError(400, "INVALID_BIOMETRIC_SIGNATURE", "Chữ ký sinh trắc không hợp lệ.");
    }
    const publicKey = await importBiometricPublicKey(decodeBase64(credential.publicKey, "publicKey"));
    const valid = await crypto.subtle.verify({name: "ECDSA", hash: "SHA-256"}, publicKey,
        signature, new TextEncoder().encode(challenge.message));
    if (!valid) {
      throw new ApiError(401, "BIOMETRIC_SIGNATURE_INVALID", "Xác thực sinh trắc không hợp lệ.");
    }
    const proofId = crypto.randomUUID();
    const now = new Date();
    const expiresAt = new Date(now.getTime() + 5 * 60_000);
    await commitWrites(env, [
      updateWrite(env, "biometricChallenges", challengeId,
          {status: "VERIFIED", verifiedAt: now, keyId}),
      createWrite(env, "faceVerifications", proofId, {ownerId: actor.identity.uid,
        transferId, otpProofId: challenge.otpProofId, keyId, challengeId, faceMatched: true,
        faceSimilarity: challenge.faceSimilarity, faceThreshold: challenge.faceThreshold,
        faceTemplateHash: challenge.faceTemplateHash, liveEmbeddingHash: challenge.liveEmbeddingHash,
        status: "VERIFIED_STRONG", createdAt: now, expiresAt})
    ], firestoreTransaction);
    return {faceProofId: proofId, status: "VERIFIED_STRONG", expiresAt: expiresAt.toISOString()};
  } catch (error) {
    if (firestoreTransaction) await rollbackTransaction(env, firestoreTransaction).catch(() => undefined);
    throw error;
  }
}

async function commitTransfer(request, env, actor, transferId) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const faceProofId = String(body.faceProofId || "").trim();
  const existingIntent = await getDocument(env, "transferIntents", transferId);
  if (!existingIntent || existingIntent.ownerId !== actor.identity.uid) {
    throw new ApiError(404, "TRANSFER_NOT_FOUND", "Không tìm thấy giao dịch.");
  }
  // A client may retry after the commit response was lost. Return the immutable
  // receipt before re-checking the verification factor so the retry stays idempotent.
  if (existingIntent.status === "COMPLETED") return publicTransfer(existingIntent);
  let otp;
  let stagedOtpProof = null;
  if (existingIntent.faceRequired) {
    const otpProofId = String(body.otpProofId || "").trim();
    stagedOtpProof = await getDocument(env, "transferOtpProofs", otpProofId);
    if (!stagedOtpProof || stagedOtpProof.ownerId !== actor.identity.uid ||
        stagedOtpProof.transferId !== transferId || stagedOtpProof.status !== "VERIFIED" ||
        Date.parse(stagedOtpProof.expiresAt) <= Date.now()) {
      throw new ApiError(409, "OTP_PROOF_INVALID",
          "Xác thực OTP không hợp lệ hoặc đã hết hạn.");
    }
    otp = {challengeId: stagedOtpProof.challengeId, proofId: otpProofId};
  } else {
    otp = await verifyTransferOtpBeforeCommit(env, actor, transferId, body);
  }
  for (let attempt = 0; attempt < 3; attempt += 1) {
    let firestoreTransaction;
    try {
      firestoreTransaction = await beginTransaction(env);
      const intentReference = documentName(env, "transferIntents", transferId);
      const challengeReference = documentName(env, "authChallenges", otp.challengeId);
      const consumptionReference = documentName(env, "challengeConsumptions", otp.challengeId);
      const firstReferences = [intentReference, challengeReference, consumptionReference];
      if (stagedOtpProof) {
        firstReferences.push(documentName(env, "transferOtpProofs", otp.proofId));
      }
      const first = await getDocumentsInTransaction(env, firstReferences, firestoreTransaction);
      const intent = first.get(intentReference);
      const challenge = first.get(challengeReference);
      const consumed = first.get(consumptionReference);
      const otpProof = stagedOtpProof ? first.get(firstReferences[3]) : null;
      if (!intent || intent.ownerId !== actor.identity.uid) throw new ApiError(404, "TRANSFER_NOT_FOUND", "Không tìm thấy giao dịch.");
      if (intent.status === "COMPLETED") {
        await rollbackTransaction(env, firestoreTransaction).catch(() => undefined);
        return publicTransfer(intent);
      }
      if (intent.status !== "PENDING_2FA" || Date.parse(intent.expiresAt) <= Date.now()) {
        throw new ApiError(409, "TRANSFER_EXPIRED", "Yêu cầu chuyển tiền đã hết hạn hoặc không còn xử lý được.");
      }
      const invalidChallenge = consumed || !challenge || challenge.status !== "PENDING" ||
          challenge.targetId !== transferId;
      const invalidOtp = stagedOtpProof
        ? (!otpProof || otpProof.ownerId !== actor.identity.uid ||
          otpProof.transferId !== transferId || otpProof.challengeId !== otp.challengeId ||
          otpProof.status !== "VERIFIED" || Date.parse(otpProof.expiresAt) <= Date.now())
        : !constantTimeEqual(await hashOtp(otp.challengeId, otp.code, env.OTP_PEPPER),
            challenge?.codeHash || "");
      if (invalidChallenge || invalidOtp) {
        throw new ApiError(409, "OTP_ALREADY_USED", "OTP không còn sử dụng được.");
      }
      const references = [documentName(env, "bankAccounts", intent.sourceAccountId)];
      if (intent.destinationAccountId) references.push(documentName(env, "bankAccounts", intent.destinationAccountId));
      if (intent.faceRequired) {
        if (!faceProofId) throw new ApiError(409, "FACE_PROOF_REQUIRED", "Giao dịch giá trị cao cần face proof.");
        references.push(documentName(env, "faceVerifications", faceProofId));
      }
      const related = await getDocumentsInTransaction(env, references, firestoreTransaction);
      const source = related.get(references[0]);
      const destination = intent.destinationAccountId ? related.get(references[1]) : null;
      const face = intent.faceRequired ? related.get(references[references.length - 1]) : null;
      if (!source || source.ownerId !== actor.identity.uid || source.type !== "CHECKING" || source.status !== "ACTIVE") {
        throw new ApiError(409, "INVALID_SOURCE_ACCOUNT", "Tài khoản nguồn không còn hợp lệ.");
      }
      if (destination && (destination.status !== "ACTIVE" || destination.type !== "CHECKING")) {
        throw new ApiError(409, "INVALID_DESTINATION", "Tài khoản nhận không còn hoạt động.");
      }
      if (intent.faceRequired && (!face || face.ownerId !== actor.identity.uid || face.transferId !== transferId ||
          face.otpProofId !== otp.proofId ||
          face.status !== "VERIFIED_STRONG" || Date.parse(face.expiresAt) <= Date.now())) {
        throw new ApiError(409, "BIOMETRIC_PROOF_INVALID",
            "Xác thực sinh trắc không hợp lệ, đã dùng hoặc hết hạn.");
      }
      const amount = Number(intent.amountMinor);
      const sourceBalance = Number(source.balanceMinor || 0);
      if (sourceBalance < amount) throw new ApiError(409, "INSUFFICIENT_FUNDS", "Số dư khả dụng không đủ.");
      const today = utcDateKey();
      const used = source.dailyTransferDate === today ? Number(source.dailyTransferMinor || 0) : 0;
      if (used + amount > transferLimits(env).dailyMinor) {
        throw new ApiError(409, "DAILY_LIMIT_EXCEEDED", "Đã vượt hạn mức chuyển tiền trong ngày.");
      }
      const now = new Date();
      const sourceAfter = sourceBalance - amount;
      const writes = [
        updateWrite(env, "bankAccounts", source.id, {balanceMinor: sourceAfter,
          dailyTransferDate: today, dailyTransferMinor: used + amount, updatedAt: now}),
        updateWrite(env, "transferIntents", transferId, {status: "COMPLETED", completedAt: now,
          updatedAt: now, balanceAfterMinor: sourceAfter}),
        createWrite(env, "transactions", intent.transactionId, {ownerId: actor.identity.uid,
          accountId: source.id, type: intent.kind === "INTERNAL" ? "INTERNAL_TRANSFER" : "INTERBANK_TRANSFER",
          amountMinor: amount, currency: intent.currency, status: "COMPLETED",
          balanceBeforeMinor: sourceBalance, balanceAfterMinor: sourceAfter,
          counterpartyName: intent.destinationAccountName,
          counterpartyAccountMasked: maskAccountNumber(intent.destinationAccountNumber),
          note: intent.note || "", direction: "DEBIT",
          transferId, createdAt: now, completedAt: now}),
        createWrite(env, "ledgerEntries", `${intent.transactionId}-debit`, {transactionId: intent.transactionId,
          accountId: source.id, ownerId: actor.identity.uid, direction: "DEBIT", amountMinor: amount, createdAt: now}),
        createWrite(env, "ledgerEntries", `${intent.transactionId}-credit`, {transactionId: intent.transactionId,
          accountId: destination ? destination.id : "INTERBANK_CLEARING", ownerId: destination ? destination.ownerId : "SYSTEM",
          direction: "CREDIT", amountMinor: amount, createdAt: now})
      ];
      writes.push(updateWrite(env, "authChallenges", otp.challengeId,
          {status: "VERIFIED", verifiedAt: now}));
      writes.push(createWrite(env, "challengeConsumptions", otp.challengeId, {
        ownerId: actor.identity.uid, purpose: "TRANSFER", targetId: transferId, consumedAt: now
      }));
      if (intent.faceRequired) {
        writes.push(updateWrite(env, "faceVerifications", faceProofId,
            {status: "CONSUMED", consumedAt: now}));
        writes.push(updateWrite(env, "transferOtpProofs", otp.proofId,
            {status: "CONSUMED", consumedAt: now}));
      }
      if (destination) {
        const destinationBefore = Number(destination.balanceMinor || 0);
        writes.push(updateWrite(env, "bankAccounts", destination.id,
            {balanceMinor: destinationBefore + amount, updatedAt: now}));
        writes.push(createWrite(env, "transactions", `${intent.transactionId}-incoming`, {
          ownerId: destination.ownerId, accountId: destination.id, type: "INTERNAL_TRANSFER",
          amountMinor: amount, currency: intent.currency, status: "COMPLETED",
          balanceBeforeMinor: destinationBefore, balanceAfterMinor: destinationBefore + amount,
          counterpartyName: "TNBANK CUSTOMER", counterpartyAccountMasked: maskAccountNumber(source.accountNumber),
          note: intent.note || "", direction: "INCOMING", transferId, createdAt: now, completedAt: now
        }));
      }
      await commitWrites(env, writes, firestoreTransaction);
      return {...publicTransfer({...intent, id: transferId, status: "COMPLETED", completedAt: now,
        balanceAfterMinor: sourceAfter}), sourceMasked: maskAccountNumber(source.accountNumber)};
    } catch (error) {
      if (firestoreTransaction) await rollbackTransaction(env, firestoreTransaction).catch(() => undefined);
      if (error instanceof ApiError) throw error;
      const retryable = error instanceof GoogleApiError && (error.status === 409 || error.code === "ABORTED");
      if (!retryable || attempt === 2) {
        if (retryable) {
          const latest = await getDocument(env, "transferIntents", transferId).catch(() => null);
          if (latest?.ownerId === actor.identity.uid && latest.status === "COMPLETED") {
            return publicTransfer(latest);
          }
        }
        throw error;
      }
    }
  }
  throw new ApiError(409, "TRANSFER_CONTENTION", "Tài khoản đang bận, vui lòng tra cứu lại trạng thái.");
}

function routeTransferId(pathname, suffix = "") {
  const ending = suffix ? `/${suffix}` : "";
  const match = pathname.match(new RegExp(`^/v1/transfers/([^/]+)${ending}$`));
  return match && decodeURIComponent(match[1]);
}

async function createSandboxPayment(request, env, actor) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const requestId = String(body.requestId || "").trim();
  const sourceAccountId = String(body.sourceAccountId || "").trim();
  const merchantReference = String(body.merchantReference || "").trim();
  const amountMinor = Number(body.amountMinor);
  if (!/^[A-Za-z0-9_-]{16,64}$/.test(requestId) || !sourceAccountId ||
      !Number.isSafeInteger(amountMinor) || amountMinor <= 0 ||
      amountMinor > transferLimits(env).perTransactionMinor ||
      merchantReference.length < 3 || merchantReference.length > 100) {
    throw new ApiError(400, "INVALID_PAYMENT", "Thông tin payment sandbox không hợp lệ.");
  }
  const account = await getDocument(env, "bankAccounts", sourceAccountId);
  if (!account || account.ownerId !== actor.identity.uid ||
      account.type !== "CHECKING" || account.status !== "ACTIVE") {
    throw new ApiError(409, "INVALID_SOURCE_ACCOUNT", "Tài khoản nguồn không hợp lệ.");
  }
  const paymentId = `pay_${requestId}`;
  const existing = await getDocument(env, "paymentIntents", paymentId);
  if (existing) {
    if (existing.ownerId !== actor.identity.uid || existing.sourceAccountId !== sourceAccountId ||
        Number(existing.amountMinor) !== amountMinor || existing.merchantReference !== merchantReference) {
      throw new ApiError(409, "IDEMPOTENCY_CONFLICT", "requestId đã dùng cho payment khác.");
    }
    return existing;
  }
  const now = new Date();
  const payment = {ownerId: actor.identity.uid, sourceAccountId, amountMinor, currency: "VND",
    merchantReference, status: "PENDING", createdAt: now, updatedAt: now};
  await createDocument(env, "paymentIntents", paymentId, payment);
  return {id: paymentId, ...payment};
}

async function sandboxPaymentCallback(request, env) {
  const rawBody = await request.text();
  const timestampHeader = request.headers.get("X-TNBANK-Timestamp") || "";
  const signature = request.headers.get("X-TNBANK-Signature") || "";
  try { validateWebhookTimestamp(timestampHeader); }
  catch (error) { throw new ApiError(401, "WEBHOOK_EXPIRED", error.message); }
  const expected = await hmacHex(env.PAYMENT_WEBHOOK_SECRET, `${timestampHeader}.${rawBody}`);
  if (!safeEqualHex(expected, signature)) {
    throw new ApiError(401, "INVALID_WEBHOOK_SIGNATURE", "Chữ ký callback không hợp lệ.");
  }
  let body;
  try { body = JSON.parse(rawBody); }
  catch { throw new ApiError(400, "INVALID_JSON", "Callback JSON không hợp lệ."); }
  const eventId = String(body.eventId || "").trim();
  const paymentId = String(body.paymentId || "").trim();
  const status = String(body.status || "").trim().toUpperCase();
  if (!/^[A-Za-z0-9_-]{8,100}$/.test(eventId) || !paymentId ||
      !["COMPLETED", "FAILED", "REVERSED"].includes(status)) {
    throw new ApiError(400, "INVALID_WEBHOOK", "Dữ liệu callback không hợp lệ.");
  }
  const priorEvent = await getDocument(env, "webhookEvents", eventId);
  if (priorEvent) return {eventId, paymentId: priorEvent.paymentId, status: priorEvent.status, duplicate: true};
  const payment = await getDocument(env, "paymentIntents", paymentId);
  if (!payment) throw new ApiError(404, "PAYMENT_NOT_FOUND", "Không tìm thấy payment intent.");
  const allowed = payment.status === "PENDING" ||
    (payment.status === "COMPLETED" && status === "REVERSED") || payment.status === status;
  if (!allowed) throw new ApiError(409, "INVALID_PAYMENT_TRANSITION", "Chuyển trạng thái payment không hợp lệ.");
  const now = new Date();
  await commitWrites(env, [
    createWrite(env, "webhookEvents", eventId, {paymentId, status, receivedAt: now}),
    updateWrite(env, "paymentIntents", paymentId, {status, updatedAt: now,
      completedAt: status === "COMPLETED" ? now : payment.completedAt || null,
      reversedAt: status === "REVERSED" ? now : null})
  ]);
  return {eventId, paymentId, status, duplicate: false};
}

function routePaymentId(pathname) {
  const match = pathname.match(/^\/v1\/payments\/sandbox\/intents\/([^/]+)$/);
  return match && decodeURIComponent(match[1]);
}

function publicUtilityOrder(order) {
  return {orderId: order.id, transactionId: order.transactionId, status: order.status,
    category: order.category, itemId: order.itemId, itemName: order.itemName,
    providerName: order.providerName, targetReference: order.targetReference,
    amountMinor: Number(order.amountMinor), currency: order.currency,
    sourceAccountId: order.sourceAccountId, createdAt: order.createdAt,
    completedAt: order.completedAt || null, reversedAt: order.reversedAt || null,
    balanceAfterMinor: order.balanceAfterMinor == null ? null : Number(order.balanceAfterMinor)};
}

function resolveUtilityProduct(input) {
  if (input.category === "BILL") {
    const bill = lookupDemoBill(input.itemId, input.targetReference);
    if (bill.amountMinor !== input.amountMinor) throw new ApiError(409, "BILL_CHANGED", "Số tiền hóa đơn đã thay đổi, vui lòng tra cứu lại.");
    return {itemName: `${bill.providerName} ${bill.period}`, providerName: bill.providerName};
  }
  const product = (UTILITY_CATALOG[input.category] || []).find((item) => item.id === input.itemId);
  if (!product || product.priceMinor !== input.amountMinor) {
    throw new ApiError(409, "CATALOG_CHANGED", "Sản phẩm hoặc giá đã thay đổi.");
  }
  if (input.category === "MOBILE_TOPUP" && !/^\+?[0-9]{9,15}$/.test(input.targetReference)) {
    throw new ApiError(400, "INVALID_PHONE", "Số điện thoại nạp tiền không hợp lệ.");
  }
  return {itemName: product.name, providerName: product.provider};
}

async function prepareUtilityOrder(request, env, actor) {
  requireCustomerActor(actor);
  let input;
  try { input = validateUtilityOrder(await readJson(request)); }
  catch (error) { if (error instanceof ApiError) throw error; throw new ApiError(400, "INVALID_ORDER", error.message); }
  const product = resolveUtilityProduct(input);
  const source = await getDocument(env, "bankAccounts", input.sourceAccountId);
  if (!source || source.ownerId !== actor.identity.uid || source.type !== "CHECKING" || source.status !== "ACTIVE") {
    throw new ApiError(409, "INVALID_SOURCE_ACCOUNT", "Tài khoản nguồn không hợp lệ.");
  }
  if (Number(source.balanceMinor || 0) < input.amountMinor) throw new ApiError(409, "INSUFFICIENT_FUNDS", "Số dư không đủ.");
  const orderId = `util_${input.requestId}`;
  const existing = await getDocument(env, "utilityOrders", orderId);
  if (existing) {
    if (existing.ownerId !== actor.identity.uid || existing.sourceAccountId !== input.sourceAccountId ||
        existing.category !== input.category || existing.itemId !== input.itemId ||
        existing.targetReference !== input.targetReference || Number(existing.amountMinor) !== input.amountMinor) {
      throw new ApiError(409, "IDEMPOTENCY_CONFLICT", "requestId đã dùng cho order khác.");
    }
    return publicUtilityOrder(existing);
  }
  const now = new Date();
  const order = {...input, ...product, ownerId: actor.identity.uid, status: "PENDING_2FA",
    transactionId: crypto.randomUUID(), createdAt: now, updatedAt: now,
    expiresAt: new Date(now.getTime() + 10 * 60_000)};
  await createDocument(env, "utilityOrders", orderId, order);
  return publicUtilityOrder({id: orderId, ...order});
}

async function getUtilityOrder(env, actor, orderId) {
  requireCustomerActor(actor);
  const order = await getDocument(env, "utilityOrders", orderId);
  if (!order || order.ownerId !== actor.identity.uid) throw new ApiError(404, "ORDER_NOT_FOUND", "Không tìm thấy order.");
  return publicUtilityOrder(order);
}

async function listUtilityOrders(url, env, actor) {
  requireCustomerActor(actor);
  const items = await queryCollection(env, "utilityOrders", "ownerId", actor.identity.uid, 50);
  return items.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt)).map(publicUtilityOrder);
}

async function commitUtilityOrder(request, env, actor, orderId) {
  requireCustomerActor(actor);
  const body = await readJson(request);
  const challengeId = String(body.challengeId || "").trim();
  let code;
  try { code = validateOtpCode(body.code); } catch (error) { throw new ApiError(400, "INVALID_OTP", error.message); }
  const existing = await getDocument(env, "utilityOrders", orderId);
  if (!existing || existing.ownerId !== actor.identity.uid) throw new ApiError(404, "ORDER_NOT_FOUND", "Không tìm thấy order.");
  if (existing.status === "COMPLETED") return publicUtilityOrder(existing);
  const initialChallenge = await getDocument(env, "authChallenges", challengeId);
  if (!initialChallenge || initialChallenge.ownerId !== actor.identity.uid ||
      initialChallenge.purpose !== "UTILITY_ORDER" || initialChallenge.targetId !== orderId ||
      challengeState(initialChallenge) !== "PENDING") {
    throw new ApiError(409, "OTP_NOT_USABLE", "OTP không hợp lệ cho order này.");
  }
  const codeHash = await hashOtp(challengeId, code, env.OTP_PEPPER);
  if (!constantTimeEqual(codeHash, initialChallenge.codeHash)) {
    const remaining = Math.max(0, Number(initialChallenge.attemptsRemaining) - 1);
    await updateWriteChallenge(env, challengeId, {attemptsRemaining: remaining,
      status: remaining === 0 ? "LOCKED" : "PENDING", lastAttemptAt: new Date()});
    throw new ApiError(400, "OTP_INCORRECT", `Mã OTP không đúng. Còn ${remaining} lần thử.`);
  }
  for (let attempt = 0; attempt < 3; attempt += 1) {
    let transaction;
    try {
      transaction = await beginTransaction(env);
      const orderRef = documentName(env, "utilityOrders", orderId);
      const challengeRef = documentName(env, "authChallenges", challengeId);
      const consumedRef = documentName(env, "challengeConsumptions", challengeId);
      const first = await getDocumentsInTransaction(env, [orderRef, challengeRef, consumedRef], transaction);
      const order = first.get(orderRef); const challenge = first.get(challengeRef); const consumed = first.get(consumedRef);
      if (!order || order.ownerId !== actor.identity.uid) throw new ApiError(404, "ORDER_NOT_FOUND", "Không tìm thấy order.");
      if (order.status === "COMPLETED") { await rollbackTransaction(env, transaction).catch(() => undefined); return publicUtilityOrder(order); }
      if (order.status !== "PENDING_2FA" || Date.parse(order.expiresAt) <= Date.now()) throw new ApiError(409, "ORDER_EXPIRED", "Order đã hết hạn.");
      if (consumed || !challenge || challenge.status !== "PENDING" || challenge.targetId !== orderId ||
          !constantTimeEqual(await hashOtp(challengeId, code, env.OTP_PEPPER), challenge.codeHash)) {
        throw new ApiError(409, "OTP_ALREADY_USED", "OTP không còn sử dụng được.");
      }
      const accountRef = documentName(env, "bankAccounts", order.sourceAccountId);
      const second = await getDocumentsInTransaction(env, [accountRef], transaction);
      const source = second.get(accountRef);
      if (!source || source.ownerId !== actor.identity.uid || source.type !== "CHECKING" || source.status !== "ACTIVE") {
        throw new ApiError(409, "INVALID_SOURCE_ACCOUNT", "Tài khoản nguồn không hợp lệ.");
      }
      const amount = Number(order.amountMinor); const before = Number(source.balanceMinor || 0);
      if (before < amount) throw new ApiError(409, "INSUFFICIENT_FUNDS", "Số dư không đủ.");
      const now = new Date(); const after = before - amount;
      await commitWrites(env, [
        updateWrite(env, "bankAccounts", source.id, {balanceMinor: after, updatedAt: now}),
        updateWrite(env, "utilityOrders", orderId, {status: "COMPLETED", completedAt: now, updatedAt: now, balanceAfterMinor: after}),
        updateWrite(env, "authChallenges", challengeId, {status: "VERIFIED", verifiedAt: now}),
        createWrite(env, "challengeConsumptions", challengeId, {ownerId: actor.identity.uid, purpose: "UTILITY_ORDER", targetId: orderId, consumedAt: now}),
        createWrite(env, "transactions", order.transactionId, {ownerId: actor.identity.uid, accountId: source.id,
          type: "UTILITY_PAYMENT", amountMinor: amount, currency: "VND", status: "COMPLETED",
          balanceBeforeMinor: before, balanceAfterMinor: after, utilityOrderId: orderId,
          counterpartyName: order.providerName, createdAt: now, completedAt: now}),
        createWrite(env, "ledgerEntries", `${order.transactionId}-debit`, {transactionId: order.transactionId,
          accountId: source.id, ownerId: actor.identity.uid, direction: "DEBIT", amountMinor: amount, createdAt: now}),
        createWrite(env, "ledgerEntries", `${order.transactionId}-credit`, {transactionId: order.transactionId,
          accountId: "UTILITY_CLEARING", ownerId: "SYSTEM", direction: "CREDIT", amountMinor: amount, createdAt: now})
      ], transaction);
      return publicUtilityOrder({...order, id: orderId, status: "COMPLETED", completedAt: now, balanceAfterMinor: after});
    } catch (error) {
      if (transaction) await rollbackTransaction(env, transaction).catch(() => undefined);
      if (error instanceof ApiError) throw error;
      const retryable = error instanceof GoogleApiError && (error.status === 409 || error.code === "ABORTED");
      if (!retryable || attempt === 2) {
        if (retryable) { const latest = await getDocument(env, "utilityOrders", orderId).catch(() => null);
          if (latest?.ownerId === actor.identity.uid && latest.status === "COMPLETED") return publicUtilityOrder(latest); }
        throw error;
      }
    }
  }
  throw new ApiError(409, "ORDER_CONTENTION", "Tài khoản đang bận, vui lòng tra cứu order.");
}

function routeUtilityOrderId(pathname, suffix = "") {
  const ending = suffix ? `/${suffix}` : "";
  const match = pathname.match(new RegExp(`^/v1/utilities/orders/([^/]+)${ending}$`));
  return match && decodeURIComponent(match[1]);
}

async function utilityProviderCallback(request, env) {
  const rawBody = await request.text();
  const timestamp = request.headers.get("X-TNBANK-Timestamp") || "";
  const signature = request.headers.get("X-TNBANK-Signature") || "";
  try { validateWebhookTimestamp(timestamp); }
  catch (error) { throw new ApiError(401, "WEBHOOK_EXPIRED", error.message); }
  const expected = await hmacHex(env.PAYMENT_WEBHOOK_SECRET, `${timestamp}.${rawBody}`);
  if (!safeEqualHex(expected, signature)) throw new ApiError(401, "INVALID_WEBHOOK_SIGNATURE", "Chữ ký provider không hợp lệ.");
  let body;
  try { body = JSON.parse(rawBody); } catch { throw new ApiError(400, "INVALID_JSON", "Callback JSON không hợp lệ."); }
  const eventId = String(body.eventId || "").trim();
  const orderId = String(body.orderId || "").trim();
  const requestedStatus = String(body.status || "").trim().toUpperCase();
  if (!/^[A-Za-z0-9_-]{8,100}$/.test(eventId) || !orderId || !["FAILED", "REVERSED"].includes(requestedStatus)) {
    throw new ApiError(400, "INVALID_WEBHOOK", "Callback utility không hợp lệ.");
  }
  let transaction;
  try {
    transaction = await beginTransaction(env);
    const orderRef = documentName(env, "utilityOrders", orderId);
    const eventRef = documentName(env, "utilityProviderEvents", eventId);
    const first = await getDocumentsInTransaction(env, [orderRef, eventRef], transaction);
    const order = first.get(orderRef); const prior = first.get(eventRef);
    if (prior) { await rollbackTransaction(env, transaction).catch(() => undefined);
      return {eventId, orderId: prior.orderId, status: prior.status, duplicate: true}; }
    if (!order) throw new ApiError(404, "ORDER_NOT_FOUND", "Không tìm thấy order.");
    const now = new Date();
    const writes = [createWrite(env, "utilityProviderEvents", eventId,
      {orderId, requestedStatus, status: requestedStatus, receivedAt: now})];
    let finalStatus = "FAILED";
    if (order.status === "COMPLETED") {
      const sourceRef = documentName(env, "bankAccounts", order.sourceAccountId);
      const source = (await getDocumentsInTransaction(env, [sourceRef], transaction)).get(sourceRef);
      if (!source) throw new ApiError(409, "SOURCE_NOT_FOUND", "Không thể hoàn tiền vì tài khoản không tồn tại.");
      const amount = Number(order.amountMinor); const before = Number(source.balanceMinor || 0);
      const reversalId = `${order.transactionId}-reversal`; finalStatus = "REVERSED";
      writes.push(updateWrite(env, "bankAccounts", source.id, {balanceMinor: before + amount, updatedAt: now}));
      writes.push(updateWrite(env, "utilityOrders", orderId, {status: "REVERSED", reversedAt: now,
        updatedAt: now, balanceAfterMinor: before + amount, reversalTransactionId: reversalId}));
      writes.push(createWrite(env, "transactions", reversalId, {ownerId: order.ownerId, accountId: source.id,
        type: "REVERSAL", amountMinor: amount, currency: "VND", status: "COMPLETED",
        balanceBeforeMinor: before, balanceAfterMinor: before + amount, utilityOrderId: orderId,
        reversesTransactionId: order.transactionId, createdAt: now, completedAt: now}));
      writes.push(createWrite(env, "ledgerEntries", `${reversalId}-debit`, {transactionId: reversalId,
        accountId: "UTILITY_CLEARING", ownerId: "SYSTEM", direction: "DEBIT", amountMinor: amount, createdAt: now}));
      writes.push(createWrite(env, "ledgerEntries", `${reversalId}-credit`, {transactionId: reversalId,
        accountId: source.id, ownerId: order.ownerId, direction: "CREDIT", amountMinor: amount, createdAt: now}));
    } else if (order.status === "PENDING_2FA") {
      writes.push(updateWrite(env, "utilityOrders", orderId, {status: "FAILED", failedAt: now, updatedAt: now}));
    } else if (["FAILED", "REVERSED"].includes(order.status)) {
      finalStatus = order.status;
    } else throw new ApiError(409, "INVALID_ORDER_TRANSITION", "Không thể reversal order ở trạng thái hiện tại.");
    writes[0] = createWrite(env, "utilityProviderEvents", eventId,
      {orderId, requestedStatus, status: finalStatus, receivedAt: now});
    await commitWrites(env, writes, transaction);
    return {eventId, orderId, status: finalStatus, duplicate: false};
  } catch (error) {
    if (transaction) await rollbackTransaction(env, transaction).catch(() => undefined);
    throw error;
  }
}

const DEMO_BRANCHES = Object.freeze([
  {id: "HCM-HQ", name: "TNBANK Nguyễn Huệ", address: "22 Nguyễn Huệ, Quận 1, TP.HCM",
    latitude: 10.7739, longitude: 106.7035, openingHours: "08:00-17:00 T2-T6"},
  {id: "HCM-D3", name: "TNBANK Quận 3", address: "120 Võ Văn Tần, Quận 3, TP.HCM",
    latitude: 10.7824, longitude: 106.6873, openingHours: "08:00-17:00 T2-T6"},
  {id: "HCM-BT", name: "TNBANK Bình Thạnh", address: "180 Xô Viết Nghệ Tĩnh, Bình Thạnh, TP.HCM",
    latitude: 10.8015, longitude: 106.7107, openingHours: "08:00-17:00 T2-T6"},
  {id: "HCM-PN", name: "TNBANK Phú Nhuận", address: "90 Phan Đăng Lưu, Phú Nhuận, TP.HCM",
    latitude: 10.7991, longitude: 106.6799, openingHours: "08:00-17:00 T2-T6"},
  {id: "HCM-TD", name: "TNBANK Thủ Đức", address: "12 Võ Văn Ngân, Thủ Đức, TP.HCM",
    latitude: 10.8499, longitude: 106.7719, openingHours: "08:00-17:00 T2-T6"}
]);

async function listBranches(env) {
  const query = () => runStructuredQuery(env, {from: [{collectionId: "branches"}], limit: 50});
  let branches = await query();
  if (!branches.length) {
    try { await commitWrites(env, DEMO_BRANCHES.map((branch) => createWrite(env, "branches", branch.id,
      {...branch, active: true, createdAt: new Date()}))); }
    catch (error) { if (!(error instanceof GoogleApiError && error.status === 409)) throw error; }
    branches = await query();
  }
  return branches.filter((branch) => branch.active !== false).map((branch) => ({id: branch.id,
    name: branch.name, address: branch.address, latitude: Number(branch.latitude),
    longitude: Number(branch.longitude), openingHours: branch.openingHours || ""}));
}

async function computeWalkingNavigation(request, env, actor) {
  requireCustomerActor(actor);
  const body = await readJson(request); let origin;
  try { origin = validateCoordinate(body.latitude, body.longitude); }
  catch (error) { throw new ApiError(400, "INVALID_LOCATION", error.message); }
  const branches = await listBranches(env);
  if (!branches.length) throw new ApiError(404, "NO_BRANCH", "Không có chi nhánh đang hoạt động.");
  const candidates = nearestCandidates(origin, branches, 3); const evaluated = [];
  for (const branch of candidates) {
    try {
      const route = await fetchWalkingRoute(env.ROUTE_API_BASE_URL ||
        "https://valhalla1.openstreetmap.de", origin, branch);
      evaluated.push({branch, route});
    } catch {
      evaluated.push({branch, route: null, error: "ROUTE_UNAVAILABLE"});
    }
  }
  let selected;
  try { selected = selectShortestWalkingRoute(evaluated); }
  catch { throw new ApiError(502, "ROUTE_UNAVAILABLE", "Không thể tính tuyến đi bộ lúc này."); }
  return {travelMode: "WALK", origin, branches, evaluated: evaluated.map((item) => ({
    branchId: item.branch.id, straightLineMeters: item.branch.straightLineMeters,
    walkingDistanceMeters: item.route?.distanceMeters || null, routeAvailable: Boolean(item.route)})),
  selectedBranch: selected.branch, distanceMeters: selected.route.distanceMeters,
  durationSeconds: selected.route.durationSeconds, polyline: selected.route.polyline};
}

async function monthlyTransactionSummary(env, ownerId, suppliedTransactions = null) {
  const transactions = suppliedTransactions ||
    await queryCollection(env, "transactions", "ownerId", ownerId, 200);
  const now = new Date(); const monthStart = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), 1);
  const current = transactions.filter((item) => item.status === "COMPLETED" && Date.parse(item.createdAt) >= monthStart);
  let incomingMinor = 0; let outgoingMinor = 0;
  for (const item of current) {
    const amount = Number(item.amountMinor || 0);
    const incoming = item.direction === "INCOMING" || item.type === "DEPOSIT" ||
      Number(item.balanceAfterMinor || 0) > Number(item.balanceBeforeMinor || 0);
    if (incoming) incomingMinor += amount; else outgoingMinor += amount;
  }
  return {count: current.length, incomingMinor, outgoingMinor,
    month: `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, "0")}`};
}

function aiAccountTypeLabel(type) {
  return {CHECKING: "Tài khoản thanh toán", SAVING: "Tài khoản tiết kiệm",
    MORTGAGE: "Tài khoản tín dụng"}[type] || "Tài khoản";
}

function aiAccountStatusLabel(status) {
  return {ACTIVE: "Đang hoạt động", LOCKED: "Đã khóa", CLOSED: "Đã đóng"}[status] || status;
}

async function authorizedBankingContext(env, actor, intent) {
  if (!["ACCOUNT_OVERVIEW", "VIEW_TRANSACTIONS", "VIEW_MONTH_TRANSACTIONS"].includes(intent)) return null;
  const ownerId = actor.identity.uid;
  const [profile, accounts, transactions] = await Promise.all([
    getDocument(env, "customerProfiles", ownerId),
    queryCollection(env, "bankAccounts", "ownerId", ownerId, 20),
    queryCollection(env, "transactions", "ownerId", ownerId, 200)
  ]);
  const context = {
    customer: profile ? {fullName: profile.fullName || "", customerId: profile.customerId || ""} : null,
    accounts: accounts.map((item) => ({
      type: item.type || "", typeLabel: aiAccountTypeLabel(item.type),
      maskedAccountNumber: maskAccountNumber(item.accountNumber || ""),
      currency: item.currency || "VND", status: item.status || "",
      statusLabel: aiAccountStatusLabel(item.status), balanceMinor: Number(item.balanceMinor || 0)
    }))
  };
  if (intent === "VIEW_MONTH_TRANSACTIONS") {
    context.monthlySummary = await monthlyTransactionSummary(env, ownerId, transactions);
  }
  if (intent === "VIEW_TRANSACTIONS") {
    const recent = transactions.filter((item) => item.status === "COMPLETED")
        .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt)).slice(0, 10);
    context.recentTransactions = await Promise.all(recent.map(async (item) => ({
      type: item.type || "", direction: item.direction || "",
          amountMinor: Number(item.amountMinor || 0), currency: item.currency || "VND",
          createdAt: item.createdAt, counterpartyName: redactSensitiveText(item.counterpartyName || ""),
          counterpartyAccountMasked: item.counterpartyAccountMasked || "",
          note: redactSensitiveText(await transactionNoteForOwner(env, item, ownerId))})));
  }
  return context;
}

function aiCircuitStore(env) {
  return {
    get: () => getDocument(env, "systemState", "aiGroqCircuit"),
    set: async (value) => {
      const existing = await getDocument(env, "systemState", "aiGroqCircuit");
      const data = {...value, updatedAt: new Date()};
      if (existing) await commitWrites(env, [updateWrite(env, "systemState", "aiGroqCircuit", data)]);
      else {
        try { await createDocument(env, "systemState", "aiGroqCircuit", data); }
        catch (error) { if (error instanceof GoogleApiError && error.status === 409) {
          await commitWrites(env, [updateWrite(env, "systemState", "aiGroqCircuit", data)]);
        } else throw error; }
      }
    },
    clear: () => deleteDocument(env, "systemState", "aiGroqCircuit").catch(() => undefined)
  };
}

async function chatSession(env, actor, requestedId) {
  const sessionId = String(requestedId || "").trim();
  if (sessionId) {
    if (!/^[A-Za-z0-9_-]{8,100}$/.test(sessionId)) throw new ApiError(400, "INVALID_SESSION", "Chat session không hợp lệ.");
    const existing = await getDocument(env, "chatSessions", sessionId);
    if (!existing || existing.ownerId !== actor.identity.uid) throw new ApiError(404, "CHAT_NOT_FOUND", "Không tìm thấy chat session.");
    return existing;
  }
  const id = crypto.randomUUID(); const now = new Date();
  const session = {id, ownerId: actor.identity.uid, title: "TNBANK Assistant", createdAt: now, updatedAt: now};
  await createDocument(env, "chatSessions", id, session); return session;
}

async function sendChatMessage(request, env, actor) {
  requireCustomerActor(actor); const body = await readJson(request);
  const raw = String(body.message || "").trim();
  if (!raw || raw.length > 500) throw new ApiError(400, "INVALID_MESSAGE", "Tin nhắn phải từ 1 đến 500 ký tự.");
  const session = await chatSession(env, actor, body.sessionId); const sessionId = session.id;
  const message = redactSensitiveText(raw); const intent = classifyIntent(message);
  const bankingContext = await authorizedBankingContext(env, actor, intent);
  const history = (await queryCollection(env, "chatMessages", "sessionId", sessionId, 20))
      .filter((item) => item.ownerId === actor.identity.uid).sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt))
      .slice(-8).map((item) => ({role: item.role === "USER" ? "user" : "assistant",
        content: redactSensitiveText(item.content)}));
  const messages = [{role: "system", content: systemPrompt(intent, bankingContext)}, ...history,
    {role: "user", content: message}];
  const requestId = crypto.randomUUID(); const startedAt = Date.now();
  const providerResult = await routeProviders({primary: new GroqProvider(env),
    fallback: new CloudflareWorkersAiProvider(env), messages, circuitStore: aiCircuitStore(env),
    circuitTtlMs: Number(env.GROQ_CIRCUIT_TTL_MS || 60_000),
    shortRetryMs: Number(env.GROQ_SHORT_RETRY_MS || 1_000)});
  const fallbackText = safeRuleBasedResponse(intent, bankingContext);
  const response = normalizeChatResponse({...providerResult,
    text: providerResult.text || fallbackText, intent, requestId});
  const now = new Date(); const userMessageId = crypto.randomUUID(); const assistantMessageId = crypto.randomUUID();
  await commitWrites(env, [
    createWrite(env, "chatMessages", userMessageId, {sessionId, ownerId: actor.identity.uid,
      role: "USER", content: message, createdAt: now}),
    createWrite(env, "chatMessages", assistantMessageId, {sessionId, ownerId: actor.identity.uid,
      role: "ASSISTANT", content: response.text, intent: response.intent, deepLink: response.deepLink,
      label: response.label, provider: response.provider, requestId, createdAt: now}),
    updateWrite(env, "chatSessions", sessionId, {updatedAt: now, lastIntent: response.intent}),
    createWrite(env, "aiMetrics", requestId, {ownerId: actor.identity.uid, provider: response.provider,
      latencyMs: Date.now() - startedAt, status: "SUCCESS", fallbackReason: response.fallbackReason,
      promptTokens: Number(providerResult.usage?.prompt_tokens || 0),
      completionTokens: Number(providerResult.usage?.completion_tokens || 0), createdAt: now})
  ]);
  return {sessionId, ...response};
}

async function listChatMessages(env, actor, sessionId) {
  requireCustomerActor(actor); const session = await getDocument(env, "chatSessions", sessionId);
  if (!session || session.ownerId !== actor.identity.uid) throw new ApiError(404, "CHAT_NOT_FOUND", "Không tìm thấy chat session.");
  const messages = await queryCollection(env, "chatMessages", "sessionId", sessionId, 100);
  return messages.filter((item) => item.ownerId === actor.identity.uid)
      .sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt)).map((item) => ({id: item.id,
        role: item.role, content: item.content, intent: item.intent || null, deepLink: item.deepLink || null,
        label: item.label || null, provider: item.provider || null, requestId: item.requestId || null,
        createdAt: item.createdAt}));
}

function routeChatSessionMessages(pathname) {
  const match = pathname.match(/^\/v1\/chat\/sessions\/([^/]+)\/messages$/);
  return match && decodeURIComponent(match[1]);
}
/* eslint-enable max-len */

const KYC_IMAGE_TYPES = new Map([
  ["image/jpeg", "jpg"],
  ["image/png", "png"],
  ["image/webp", "webp"]
]);
const MAX_KYC_IMAGE_BYTES = 5 * 1024 * 1024;

function requireKycImages(env) {
  if (!env.KYC_IMAGES) {
    throw new ApiError(503, "KYC_STORAGE_UNAVAILABLE", "Workers KV lưu ảnh eKYC chưa được cấu hình.");
  }
  return env.KYC_IMAGES;
}

async function readKycImage(request) {
  const contentType = (request.headers.get("Content-Type") || "").split(";")[0].toLowerCase();
  const extension = KYC_IMAGE_TYPES.get(contentType);
  if (!extension) {
    throw new ApiError(415, "UNSUPPORTED_IMAGE", "Ảnh phải có định dạng JPEG, PNG hoặc WebP.");
  }
  const declaredLength = Number(request.headers.get("Content-Length") || 0);
  if (declaredLength > MAX_KYC_IMAGE_BYTES) {
    throw new ApiError(413, "IMAGE_TOO_LARGE", "Ảnh eKYC không được vượt quá 5 MB.");
  }
  const bytes = await request.arrayBuffer();
  if (!bytes.byteLength || bytes.byteLength > MAX_KYC_IMAGE_BYTES) {
    throw new ApiError(413, "IMAGE_TOO_LARGE", "Ảnh eKYC phải từ 1 byte đến 5 MB.");
  }
  const header = new Uint8Array(bytes.slice(0, 12));
  const jpeg = header[0] === 0xff && header[1] === 0xd8 && header[2] === 0xff;
  const png = header[0] === 0x89 && header[1] === 0x50 && header[2] === 0x4e && header[3] === 0x47;
  const webp = String.fromCharCode(...header.slice(0, 4)) === "RIFF" &&
    String.fromCharCode(...header.slice(8, 12)) === "WEBP";
  if ((contentType === "image/jpeg" && !jpeg) || (contentType === "image/png" && !png) ||
      (contentType === "image/webp" && !webp)) {
    throw new ApiError(400, "INVALID_IMAGE", "Nội dung tệp không khớp định dạng ảnh.");
  }
  return {bytes, contentType, extension};
}

function publicKycSubmission(submission) {
  if (!submission) return null;
  return {
    id: submission.id,
    ownerId: submission.ownerId,
    status: submission.status,
    submittedAt: submission.submittedAt,
    reviewedAt: submission.reviewedAt || null,
    reviewerId: submission.reviewerId || null,
    rejectionReason: submission.rejectionReason || "",
    imageAvailable: Boolean(submission.imageKey)
  };
}

async function submitKyc(request, env, actor) {
  if (actor.user.role !== "CUSTOMER") {
    throw new ApiError(403, "PERMISSION_DENIED", "Chỉ customer được gửi hồ sơ eKYC.");
  }
  if (request.headers.get("X-TNBANK-KYC-Consent") !== "accepted") {
    throw new ApiError(400, "CONSENT_REQUIRED", "Bạn phải đồng ý trước khi gửi ảnh eKYC.");
  }
  const profile = await getDocument(env, "customerProfiles", actor.identity.uid);
  if (!profile) throw new ApiError(404, "PROFILE_NOT_FOUND", "Không tìm thấy hồ sơ customer.");
  const previous = await queryCollection(env, "kycSubmissions", "ownerId", actor.identity.uid, 20);
  if (previous.some((item) => ["SUBMITTED", "APPROVED"].includes(item.status))) {
    throw new ApiError(409, "KYC_ALREADY_ACTIVE", "Hồ sơ eKYC đang chờ duyệt hoặc đã được duyệt.");
  }
  const image = await readKycImage(request);
  const submissionId = crypto.randomUUID();
  const imageKey = `kyc/${actor.identity.uid}/${submissionId}/selfie.${image.extension}`;
  const imageStore = requireKycImages(env);
  await imageStore.put(imageKey, image.bytes, {
    metadata: {ownerId: actor.identity.uid, submissionId, contentType: image.contentType}
  });
  const now = new Date();
  const submission = {
    ownerId: actor.identity.uid,
    imageKey,
    imageContentType: image.contentType,
    imageSize: image.bytes.byteLength,
    status: "SUBMITTED",
    consentVersion: "2026-11-25",
    consentAt: now,
    submittedAt: now,
    reviewedAt: null,
    reviewerId: null,
    rejectionReason: ""
  };
  try {
    await commitWrites(env, [
      createWrite(env, "kycSubmissions", submissionId, submission),
      updateWrite(env, "customerProfiles", actor.identity.uid, {kycStatus: "SUBMITTED", updatedAt: now}),
      createWrite(env, "auditLogs", crypto.randomUUID(), {
        actorId: actor.identity.uid,
        action: "KYC_SUBMITTED",
        targetType: "KYC_SUBMISSION",
        targetId: submissionId,
        beforeHash: null,
        afterHash: await sha256(`SUBMITTED:${image.bytes.byteLength}`),
        time: now
      })
    ]);
  } catch (error) {
    await imageStore.delete(imageKey).catch(() => undefined);
    throw error;
  }
  return publicKycSubmission({id: submissionId, ...submission});
}

async function getOwnKyc(env, actor) {
  if (actor.user.role !== "CUSTOMER") {
    throw new ApiError(403, "PERMISSION_DENIED", "Chỉ customer được xem hồ sơ eKYC này.");
  }
  const submissions = await queryCollection(env, "kycSubmissions", "ownerId", actor.identity.uid, 20);
  submissions.sort((left, right) => String(right.submittedAt).localeCompare(String(left.submittedAt)));
  return publicKycSubmission(submissions[0]) || {status: "NOT_SUBMITTED", rejectionReason: ""};
}

async function listKycForReview(url, env, actor) {
  const status = String(url.searchParams.get("status") || "SUBMITTED").toUpperCase();
  if (!["SUBMITTED", "APPROVED", "REJECTED", "RESUBMISSION_REQUIRED"].includes(status)) {
    throw new ApiError(400, "INVALID_ARGUMENT", "Trạng thái eKYC không hợp lệ.");
  }
  const submissions = await queryCollection(env, "kycSubmissions", "status", status, 20);
  const result = [];
  for (const submission of submissions) {
    const profile = await getDocument(env, "customerProfiles", submission.ownerId);
    result.push({...publicKycSubmission(submission), customerId: profile && profile.customerId || ""});
  }
  await createDocument(env, "auditLogs", crypto.randomUUID(), {
    actorId: actor.uid,
    action: "KYC_QUEUE_VIEWED",
    targetType: "KYC_QUEUE",
    targetId: status,
    beforeHash: null,
    afterHash: null,
    time: new Date()
  });
  return result;
}

async function getKycImage(env, actor, submissionId) {
  const submission = await getDocument(env, "kycSubmissions", submissionId);
  if (!submission) throw new ApiError(404, "NOT_FOUND", "Không tìm thấy hồ sơ eKYC.");
  const allowed = actor.user.role === "OFFICER" || submission.ownerId === actor.identity.uid;
  if (!allowed) throw new ApiError(403, "PERMISSION_DENIED", "Bạn không có quyền xem ảnh này.");
  const imageStream = await requireKycImages(env).get(submission.imageKey, {type: "stream"});
  if (!imageStream) throw new ApiError(404, "IMAGE_NOT_FOUND", "Không tìm thấy ảnh eKYC.");
  const headers = new Headers({
    "Content-Type": submission.imageContentType || "image/jpeg",
    "Cache-Control": "no-store, private",
    "Content-Disposition": `inline; filename="kyc-${submissionId}.jpg"`,
    "X-Content-Type-Options": "nosniff"
  });
  return new Response(imageStream, {status: 200, headers});
}

async function reviewKyc(request, env, actor, submissionId) {
  const body = await readJson(request);
  const decision = String(body.decision || "").trim().toUpperCase();
  const reason = String(body.reason || "").trim();
  if (!["APPROVED", "REJECTED", "RESUBMISSION_REQUIRED"].includes(decision)) {
    throw new ApiError(400, "INVALID_ARGUMENT", "Quyết định eKYC không hợp lệ.");
  }
  if (decision !== "APPROVED" && (reason.length < 5 || reason.length > 300)) {
    throw new ApiError(400, "REASON_REQUIRED", "Vui lòng nhập lý do từ 5 đến 300 ký tự.");
  }
  const submission = await getDocument(env, "kycSubmissions", submissionId);
  if (!submission) throw new ApiError(404, "NOT_FOUND", "Không tìm thấy hồ sơ eKYC.");
  if (submission.status !== "SUBMITTED") {
    throw new ApiError(409, "KYC_ALREADY_REVIEWED", "Hồ sơ eKYC đã được xử lý.");
  }
  const now = new Date();
  await commitWrites(env, [
    updateWrite(env, "kycSubmissions", submissionId, {
      status: decision,
      reviewerId: actor.uid,
      reviewedAt: now,
      rejectionReason: decision === "APPROVED" ? "" : reason
    }),
    updateWrite(env, "customerProfiles", submission.ownerId, {kycStatus: decision, updatedAt: now}),
    createWrite(env, "auditLogs", crypto.randomUUID(), {
      actorId: actor.uid,
      action: `KYC_${decision}`,
      targetType: "KYC_SUBMISSION",
      targetId: submissionId,
      beforeHash: await sha256("SUBMITTED"),
      afterHash: await sha256(`${decision}:${reason}`),
      time: now
    })
  ]);
  return {id: submissionId, status: decision};
}

async function createOtpChallenge(request, env, actor, transferMode = "OTP") {
  if (actor.user.role !== "CUSTOMER") {
    throw new ApiError(403, "PERMISSION_DENIED", "Chỉ customer được tạo thử thách 2FA.");
  }
  if (env.OTP_DEMO_MODE !== "true" && transferMode !== "SMART_OTP") {
    throw new ApiError(503, "OTP_DELIVERY_UNAVAILABLE", "Nhà cung cấp OTP production chưa được cấu hình.");
  }
  let purpose;
  let body;
  try {
    body = await readJson(request);
    purpose = sanitizePurpose(body.purpose);
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(400, "INVALID_ARGUMENT", error.message);
  }
  const targetId = String(body.targetId || "").trim();
  if (purpose === "TRANSFER") {
    const intent = targetId && await getDocument(env, "transferIntents", targetId);
    if (!intent || intent.ownerId !== actor.identity.uid || intent.status !== "PENDING_2FA" ||
        Date.parse(intent.expiresAt) <= Date.now()) {
      throw new ApiError(409, "TRANSFER_NOT_PENDING",
          "Giao dịch không tồn tại, đã hết hạn hoặc không chờ OTP.");
    }
    const expectedMode = intent.verificationMode === "SMART_OTP" ? "SMART_OTP" : "OTP";
    if (expectedMode !== transferMode) {
      throw new ApiError(409, "VERIFICATION_MODE_MISMATCH",
          expectedMode === "SMART_OTP" ? "Giao dịch này yêu cầu Smart OTP."
            : "Giao dịch này yêu cầu SMS OTP.");
    }
  } else if (purpose === "UTILITY_ORDER") {
    const order = targetId && await getDocument(env, "utilityOrders", targetId);
    if (!order || order.ownerId !== actor.identity.uid || order.status !== "PENDING_2FA" ||
        Date.parse(order.expiresAt) <= Date.now()) {
      throw new ApiError(409, "ORDER_NOT_PENDING", "Order không tồn tại, đã hết hạn hoặc không chờ OTP.");
    }
  } else if (targetId) {
    throw new ApiError(400, "INVALID_TARGET", "Purpose này không nhận targetId.");
  }
  const now = new Date();
  const rateLimit = await getDocument(env, "otpRateLimits", actor.identity.uid);
  if (rateLimit && Date.parse(rateLimit.nextAllowedAt) > now.getTime()) {
    throw new ApiError(429, "OTP_RESEND_COOLDOWN", "Vui lòng chờ 30 giây trước khi gửi lại OTP.");
  }
  const previous = await queryCollection(env, "authChallenges", "ownerId", actor.identity.uid, 20);
  const pending = previous.filter((item) => item.status === "PENDING");
  const challengeId = crypto.randomUUID();
  const code = generateOtpCode();
  const expiresAt = new Date(now.getTime() + 5 * 60_000);
  const resendAt = new Date(now.getTime() + 30_000);
  const writes = pending.map((item) => updateWrite(env, "authChallenges", item.id, {
    status: "CANCELLED", cancelledAt: now
  }));
  const rateLimitData = {ownerId: actor.identity.uid, nextAllowedAt: resendAt, updatedAt: now};
  writes.push(rateLimit
    ? updateWrite(env, "otpRateLimits", actor.identity.uid, rateLimitData)
    : createWrite(env, "otpRateLimits", actor.identity.uid, rateLimitData));
  writes.push(createWrite(env, "authChallenges", challengeId, {
      ownerId: actor.identity.uid,
      purpose,
      targetId: targetId || null,
      delivery: transferMode === "SMART_OTP" ? "SMART_OTP" : "SMS_DEMO",
      codeHash: await hashOtp(challengeId, code, env.OTP_PEPPER),
      status: "PENDING",
      attemptsRemaining: 5,
      createdAt: now,
      expiresAt,
      resendAt,
      verifiedAt: null
  }));
  try {
    await commitWrites(env, writes);
  } catch (error) {
    if (error instanceof GoogleApiError && error.status === 409) {
      throw new ApiError(429, "OTP_RESEND_COOLDOWN", "Vui lòng chờ 30 giây trước khi gửi lại OTP.");
    }
    throw error;
  }
  return {
    challengeId,
    purpose,
    targetId: targetId || null,
    expiresAt: expiresAt.toISOString(),
    resendAt: resendAt.toISOString(),
    attemptsRemaining: 5,
    delivery: transferMode === "SMART_OTP" ? "SMART_OTP" : "SMS_DEMO",
    demoCode: code
  };
}

async function createSmartOtpForTransfer(request, env, actor, transferId) {
  const body = await readJson(request);
  const intent = await getDocument(env, "transferIntents", transferId);
  if (!intent || intent.ownerId !== actor.identity.uid || intent.status !== "PENDING_2FA" ||
      intent.verificationMode !== "SMART_OTP") {
    throw new ApiError(409, "SMART_OTP_NOT_AVAILABLE",
        "Giao dịch không thuộc luồng Smart OTP.");
  }
  await verifySmartOtpPinForTransfer(env, actor, body.pin);
  const internalRequest = new Request("https://internal.tnbank/v1/2fa/challenges", {
    method: "POST", headers: {"Content-Type": "application/json"},
    body: JSON.stringify({purpose: "TRANSFER", targetId: transferId})
  });
  return createOtpChallenge(internalRequest, env, actor, "SMART_OTP");
}

async function verifyOtpChallenge(request, env, actor) {
  const body = await readJson(request);
  const challengeId = String(body.challengeId || "").trim();
  let code;
  try {
    code = validateOtpCode(body.code);
  } catch (error) {
    throw new ApiError(400, "INVALID_OTP", error.message);
  }
  const challenge = await getDocument(env, "authChallenges", challengeId);
  if (!challenge || challenge.ownerId !== actor.identity.uid) {
    throw new ApiError(404, "CHALLENGE_NOT_FOUND", "Không tìm thấy thử thách 2FA.");
  }
  const state = challengeState(challenge);
  if (state !== "PENDING") {
    const codeByState = state === "EXPIRED" ? "OTP_EXPIRED" :
      state === "LOCKED" ? "OTP_LOCKED" : "OTP_ALREADY_USED";
    throw new ApiError(409, codeByState, "Mã OTP đã hết hạn, bị khóa hoặc đã được sử dụng.");
  }
  const actualHash = await hashOtp(challengeId, code, env.OTP_PEPPER);
  if (!constantTimeEqual(actualHash, challenge.codeHash)) {
    const remaining = Math.max(0, Number(challenge.attemptsRemaining) - 1);
    await updateWriteChallenge(env, challengeId, {
      attemptsRemaining: remaining,
      status: remaining === 0 ? "LOCKED" : "PENDING",
      lastAttemptAt: new Date()
    });
    throw new ApiError(400, "OTP_INCORRECT", `Mã OTP không đúng. Còn ${remaining} lần thử.`);
  }
  const now = new Date();
  try {
    await commitWrites(env, [
      createWrite(env, "challengeConsumptions", challengeId, {
        ownerId: actor.identity.uid, purpose: challenge.purpose, consumedAt: now
      }),
      updateWrite(env, "authChallenges", challengeId, {status: "VERIFIED", verifiedAt: now}),
      createWrite(env, "auditLogs", crypto.randomUUID(), {
        actorId: actor.identity.uid,
        action: "OTP_VERIFIED",
        targetType: "AUTH_CHALLENGE",
        targetId: challengeId,
        beforeHash: null,
        afterHash: await sha256(challenge.purpose),
        time: now
      })
    ]);
  } catch (error) {
    if (error instanceof GoogleApiError && error.status === 409) {
      throw new ApiError(409, "OTP_ALREADY_USED", "Mã OTP đã được sử dụng.");
    }
    throw error;
  }
  return {challengeId, status: "VERIFIED", purpose: challenge.purpose};
}

async function updateWriteChallenge(env, challengeId, patch) {
  await commitWrites(env, [updateWrite(env, "authChallenges", challengeId, patch)]);
}

function routeKycSubmission(pathname, suffix) {
  const match = pathname.match(new RegExp(`^/v1/kyc/submissions/([^/]+)/${suffix}$`));
  return match && decodeURIComponent(match[1]);
}

function routeOfficerKycDocument(pathname) {
  const match = pathname.match(
      /^\/v1\/officer\/kyc-enrollments\/([^/]+)\/documents\/(front|back)$/);
  return match ? {enrollmentId: decodeURIComponent(match[1]), side: match[2]} : null;
}

function routeOfficerFaceTemplate(pathname) {
  const match = pathname.match(
      /^\/v1\/officer\/kyc-enrollments\/([^/]+)\/face-template$/);
  return match && decodeURIComponent(match[1]);
}

function routeCustomerUid(pathname, suffix) {
  const match = pathname.match(new RegExp(`^/v1/customers/([^/]+)/${suffix}$`));
  return match && decodeURIComponent(match[1]);
}

export async function handleRequest(request, env) {
  if (request.method === "OPTIONS") return new Response(null, {status: 204});
  const url = new URL(request.url);
  if (request.method === "GET" && url.pathname === "/health") {
    return json({data: {
      service: "tnbank-api",
      environment: env.FIREBASE_PROJECT_ID,
      highValueThresholdMinor: Number(env.HIGH_VALUE_THRESHOLD_MINOR || 10_000_000)
    }});
  }
  if (request.method === "POST" && url.pathname === "/v1/payments/sandbox/callback") {
    return json({data: await sandboxPaymentCallback(request, env)});
  }
  if (request.method === "POST" && url.pathname === "/v1/utilities/provider-callback") {
    return json({data: await utilityProviderCallback(request, env)});
  }
  const activeActor = await requireActiveUser(request, env);
  if (request.method === "POST" && url.pathname === "/v1/security/password-change-complete") {
    return json({data: await completeInitialPasswordChange(request, env, activeActor)});
  }
  if (activeActor.user.role === "CUSTOMER" && activeActor.user.mustChangePassword) {
    throw new ApiError(428, "PASSWORD_CHANGE_REQUIRED",
        "Bạn cần đổi mật khẩu tạm thời trước khi sử dụng TNBANK.");
  }
  if (request.method === "GET" && url.pathname === "/v1/security/smart-otp") {
    return json({data: await getSmartOtpStatus(env, activeActor)});
  }
  if (request.method === "PUT" && url.pathname === "/v1/security/smart-otp") {
    return json({data: await configureSmartOtp(request, env, activeActor)});
  }
  if (request.method === "PATCH" && url.pathname === "/v1/security/smart-otp") {
    return json({data: await setSmartOtpEnabled(request, env, activeActor)});
  }
  if (request.method === "POST" && url.pathname === "/v1/chat/messages") {
    return json({data: await sendChatMessage(request, env, activeActor)}, 201);
  }
  const chatMessagesSessionId = routeChatSessionMessages(url.pathname);
  if (request.method === "GET" && chatMessagesSessionId) {
    return json({data: await listChatMessages(env, activeActor, chatMessagesSessionId)});
  }
  if (request.method === "GET" && url.pathname === "/v1/navigation/branches") {
    requireCustomerActor(activeActor);
    return json({data: await listBranches(env)});
  }
  if (request.method === "POST" && url.pathname === "/v1/navigation/walking-route") {
    return json({data: await computeWalkingNavigation(request, env, activeActor)});
  }
  if (request.method === "GET" && url.pathname === "/v1/utilities/catalog") {
    return json({data: {billProviders: BILL_PROVIDERS, catalogs: UTILITY_CATALOG}});
  }
  if (request.method === "POST" && url.pathname === "/v1/utilities/bills/lookup") {
    requireCustomerActor(activeActor);
    const body = await readJson(request);
    try { return json({data: lookupDemoBill(body.providerId, body.customerCode)}); }
    catch (error) { throw new ApiError(400, "INVALID_BILL_LOOKUP", error.message); }
  }
  if (request.method === "POST" && url.pathname === "/v1/utilities/orders") {
    return json({data: await prepareUtilityOrder(request, env, activeActor)}, 201);
  }
  if (request.method === "GET" && url.pathname === "/v1/utilities/orders") {
    return json({data: await listUtilityOrders(url, env, activeActor)});
  }
  const commitUtilityId = routeUtilityOrderId(url.pathname, "commit");
  if (request.method === "POST" && commitUtilityId) {
    return json({data: await commitUtilityOrder(request, env, activeActor, commitUtilityId)});
  }
  const detailUtilityId = routeUtilityOrderId(url.pathname);
  if (request.method === "GET" && detailUtilityId) {
    return json({data: await getUtilityOrder(env, activeActor, detailUtilityId)});
  }
  if (request.method === "POST" && url.pathname === "/v1/payments/sandbox/intents") {
    return json({data: await createSandboxPayment(request, env, activeActor)}, 201);
  }
  const sandboxPaymentId = routePaymentId(url.pathname);
  if (request.method === "GET" && sandboxPaymentId) {
    const payment = await getDocument(env, "paymentIntents", sandboxPaymentId);
    if (!payment || payment.ownerId !== activeActor.identity.uid) {
      throw new ApiError(404, "PAYMENT_NOT_FOUND", "Không tìm thấy payment intent.");
    }
    return json({data: payment});
  }
  if (request.method === "POST" && url.pathname === "/v1/transfers/resolve") {
    return json({data: await resolveDestination(request, env, activeActor)});
  }
  if (request.method === "GET" && url.pathname === "/v1/beneficiaries") {
    return json({data: await listBeneficiaries(env, activeActor)});
  }
  if (request.method === "POST" && url.pathname === "/v1/beneficiaries") {
    return json({data: await saveBeneficiary(request, env, activeActor)}, 201);
  }
  if (request.method === "POST" && url.pathname === "/v1/transfers") {
    return json({data: await prepareTransfer(request, env, activeActor)}, 201);
  }
  if (request.method === "POST" && url.pathname === "/v1/security/biometric-credentials") {
    return json({data: await registerBiometricCredential(request, env, activeActor)}, 201);
  }
  const biometricChallengeTransferId = routeTransferId(url.pathname, "biometric-challenges");
  if (request.method === "POST" && biometricChallengeTransferId) {
    return json({data: await createTransferBiometricChallenge(
      request, env, activeActor, biometricChallengeTransferId
    )}, 201);
  }
  const biometricVerificationTransferId = routeTransferId(
      url.pathname, "biometric-verifications");
  if (request.method === "POST" && biometricVerificationTransferId) {
    return json({data: await verifyTransferBiometric(
      request, env, activeActor, biometricVerificationTransferId
    )}, 201);
  }
  const smartOtpTransferId = routeTransferId(url.pathname, "smart-otp");
  if (request.method === "POST" && smartOtpTransferId) {
    return json({data: await createSmartOtpForTransfer(
      request, env, activeActor, smartOtpTransferId
    )}, 201);
  }
  const verifyOtpTransferId = routeTransferId(url.pathname, "verify-otp");
  if (request.method === "POST" && verifyOtpTransferId) {
    return json({data: await verifyTransferOtpStep(
      request, env, activeActor, verifyOtpTransferId
    )}, 201);
  }
  const commitTransferId = routeTransferId(url.pathname, "commit");
  if (request.method === "POST" && commitTransferId) {
    return json({data: await commitTransfer(request, env, activeActor, commitTransferId)});
  }
  const detailTransferId = routeTransferId(url.pathname);
  if (request.method === "GET" && detailTransferId) {
    return json({data: await getTransfer(env, activeActor, detailTransferId)});
  }
  if (request.method === "GET" && url.pathname === "/v1/accounts") {
    return json({data: await listOwnAccounts(env, activeActor)});
  }
  const transactionAccountId = routeAccountId(url.pathname, "transactions");
  if (request.method === "GET" && transactionAccountId) {
    return json({data: await listAccountTransactions(url, env, activeActor, transactionAccountId)});
  }
  const depositAccountId = routeAccountId(url.pathname, "deposit");
  if (request.method === "POST" && depositAccountId) {
    return json({data: await executeMoneyOperation(
      request, env, activeActor, depositAccountId, "DEPOSIT"
    )});
  }
  const withdrawAccountId = routeAccountId(url.pathname, "withdraw");
  if (request.method === "POST" && withdrawAccountId) {
    return json({data: await executeMoneyOperation(
      request, env, activeActor, withdrawAccountId, "WITHDRAW"
    )});
  }
  const detailAccountId = routeAccountId(url.pathname);
  if (request.method === "GET" && detailAccountId) {
    return json({data: await getOwnAccount(env, activeActor, detailAccountId)});
  }
  if (request.method === "POST" && url.pathname === "/v1/kyc/submissions") {
    return json({data: await submitKyc(request, env, activeActor)}, 201);
  }
  if (request.method === "GET" && url.pathname === "/v1/kyc/me") {
    return json({data: await getOwnKyc(env, activeActor)});
  }
  const imageSubmissionId = routeKycSubmission(url.pathname, "image");
  if (request.method === "GET" && imageSubmissionId) {
    return getKycImage(env, activeActor, imageSubmissionId);
  }
  if (request.method === "POST" && url.pathname === "/v1/2fa/challenges") {
    return json({data: await createOtpChallenge(request, env, activeActor)}, 201);
  }
  if (request.method === "POST" && url.pathname === "/v1/2fa/challenges/verify") {
    return json({data: await verifyOtpChallenge(request, env, activeActor)});
  }
  const actor = await requireOfficer(request, env);
  const enrollmentDocument = routeOfficerKycDocument(url.pathname);
  if (request.method === "POST" && enrollmentDocument) {
    return json({data: await uploadOfficerKycDocument(request, env, actor,
      enrollmentDocument.enrollmentId, enrollmentDocument.side)}, 201);
  }
  const enrollmentFaceTemplate = routeOfficerFaceTemplate(url.pathname);
  if (request.method === "POST" && enrollmentFaceTemplate) {
    return json({data: await registerOfficerFaceTemplate(
      request, env, actor, enrollmentFaceTemplate
    )}, 201);
  }
  if (request.method === "POST" && url.pathname === "/v1/savings/policies") {
    return json({data: await createSavingsPolicy(request, env, actor)}, 201);
  }
  if (request.method === "GET" && url.pathname === "/v1/kyc/review") {
    return json({data: await listKycForReview(url, env, actor)});
  }
  const reviewSubmissionId = routeKycSubmission(url.pathname, "review");
  if (request.method === "PATCH" && reviewSubmissionId) {
    return json({data: await reviewKyc(request, env, actor, reviewSubmissionId)});
  }
  if (request.method === "POST" && url.pathname === "/v1/customers") {
    return json({data: await createCustomer(request, env, actor)}, 201);
  }
  if (request.method === "GET" && url.pathname === "/v1/customers/search") {
    return json({data: await searchCustomer(url, env, actor)});
  }
  const profileUid = routeCustomerUid(url.pathname, "profile");
  if (request.method === "PATCH" && profileUid) {
    return json({data: await updateCustomerProfile(request, env, actor, profileUid)});
  }
  const statusUid = routeCustomerUid(url.pathname, "status");
  if (request.method === "PATCH" && statusUid) {
    return json({data: await setCustomerStatus(request, env, actor, statusUid)});
  }
  const deleteUid = routeCustomerUid(url.pathname, "delete");
  if (request.method === "DELETE" && deleteUid) {
    return json({data: await deleteCustomer(env, actor, deleteUid)});
  }
  throw new ApiError(404, "ROUTE_NOT_FOUND", "API endpoint không tồn tại.");
}

export default {
  async fetch(request, env) {
    try {
      return await handleRequest(request, env);
    } catch (error) {
      if (error instanceof ApiError) {
        return json({error: {code: error.code, message: error.message}}, error.status);
      }
      console.error("TNBANK API request failed", {code: error.code, status: error.status});
      return json({error: {code: "INTERNAL", message: "Không thể xử lý yêu cầu."}}, 500);
    }
  }
};
