const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^\+[1-9]\d{7,14}$/;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const REQUEST_ID_PATTERN = /^[A-Za-z0-9_-]{16,64}$/;

function requireString(value, field, min, max) {
  if (typeof value !== "string") {
    throw new Error(`${field} must be a string`);
  }
  const normalized = value.trim();
  if (normalized.length < min || normalized.length > max) {
    throw new Error(`${field} length is invalid`);
  }
  return normalized;
}

export function normalizeEmail(value) {
  const email = requireString(value, "email", 5, 254).toLowerCase();
  if (!EMAIL_PATTERN.test(email)) {
    throw new Error("email is invalid");
  }
  return email;
}

export function normalizePhone(value) {
  const phone = requireString(value, "phone", 8, 16).replace(/[\s-]/g, "");
  if (!PHONE_PATTERN.test(phone)) {
    throw new Error("phone must use E.164 format");
  }
  return phone;
}

function normalizeDate(value) {
  const date = requireString(value, "dateOfBirth", 10, 10);
  if (!DATE_PATTERN.test(date)) {
    throw new Error("dateOfBirth must use YYYY-MM-DD");
  }
  const [year, month, day] = date.split("-").map(Number);
  const parsed = new Date(Date.UTC(year, month - 1, day));
  const currentYear = new Date().getUTCFullYear();
  if (year < 1900 || year > currentYear || parsed.getUTCFullYear() !== year ||
      parsed.getUTCMonth() !== month - 1 || parsed.getUTCDate() !== day) {
    throw new Error("dateOfBirth is not a valid calendar date");
  }
  return date;
}

export function validateNewPassword(value, field = "newPassword") {
  const password = requireString(value, field, 12, 128);
  if (!/[a-z]/.test(password) || !/[A-Z]/.test(password) ||
      !/\d/.test(password) || !/[^A-Za-z0-9]/.test(password)) {
    throw new Error(`${field} does not satisfy the password policy`);
  }
  return password;
}

export function validateCustomerInput(data) {
  const requestId = requireString(data.requestId, "requestId", 16, 64);
  if (!REQUEST_ID_PATTERN.test(requestId)) {
    throw new Error("requestId contains unsupported characters");
  }
  const kycEnrollmentId = requireString(data.kycEnrollmentId, "kycEnrollmentId", 36, 36);
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
      .test(kycEnrollmentId)) {
    throw new Error("kycEnrollmentId must be a UUID");
  }
  const requestedTypes = Array.isArray(data.accountTypes) ? data.accountTypes : ["CHECKING"];
  const accountTypes = [...new Set(requestedTypes.map((value) => String(value).trim().toUpperCase()))];
  if (accountTypes.length === 0 || accountTypes.length > 3 ||
      accountTypes.some((value) => !["CHECKING", "SAVING", "MORTGAGE"].includes(value))) {
    throw new Error("accountTypes must contain at least one supported account type");
  }
  if (!accountTypes.includes("CHECKING")) {
    throw new Error("accountTypes must include the mandatory CHECKING account");
  }
  const initialDepositMinor = Number(data.initialDepositMinor || 0);
  if (!Number.isSafeInteger(initialDepositMinor) || initialDepositMinor < 0 ||
      initialDepositMinor > 100_000_000 ||
      initialDepositMinor > 100_000_000) {
    throw new Error("initialDepositMinor must be between 0 and 100000000");
  }
  return {
    requestId,
    email: normalizeEmail(data.email),
    temporaryPassword: validateNewPassword(data.temporaryPassword, "temporaryPassword"),
    fullName: requireString(data.fullName, "fullName", 2, 100),
    dateOfBirth: normalizeDate(data.dateOfBirth),
    phone: normalizePhone(data.phone),
    address: requireString(data.address, "address", 5, 200),
    accountTypes,
    initialDepositMinor,
    kycEnrollmentId,
  };
}

export function validateAdditionalAccountTypes(data) {
  const requested = Array.isArray(data?.accountTypes) ? data.accountTypes : [];
  const accountTypes = [...new Set(requested.map((value) => String(value).trim().toUpperCase()))];
  if (accountTypes.length < 1 || accountTypes.length > 2 ||
      accountTypes.some((value) => !["CHECKING", "SAVING", "MORTGAGE"].includes(value))) {
    throw new Error("accountTypes must contain one or two supported account types");
  }
  return accountTypes;
}

export function validateProfilePatch(data) {
  const patch = {};
  if (Object.prototype.hasOwnProperty.call(data, "fullName")) {
    patch.fullName = requireString(data.fullName, "fullName", 2, 100);
  }
  if (Object.prototype.hasOwnProperty.call(data, "dateOfBirth")) {
    patch.dateOfBirth = normalizeDate(data.dateOfBirth);
  }
  if (Object.prototype.hasOwnProperty.call(data, "phone")) {
    patch.phone = normalizePhone(data.phone);
  }
  if (Object.prototype.hasOwnProperty.call(data, "address")) {
    patch.address = requireString(data.address, "address", 5, 200);
  }
  if (Object.keys(patch).length === 0) {
    throw new Error("profile patch is empty");
  }
  return patch;
}

