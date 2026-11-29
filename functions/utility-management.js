/* eslint-disable max-len */
const REQUEST_ID = /^[A-Za-z0-9_-]{16,64}$/;

export const UTILITY_CATALOG = Object.freeze({
  MOBILE_TOPUP: [
    {id: "viettel-50", name: "Viettel 50.000", provider: "VIETTEL", priceMinor: 50_000},
    {id: "vinaphone-100", name: "VinaPhone 100.000", provider: "VINAPHONE", priceMinor: 100_000},
    {id: "mobifone-200", name: "MobiFone 200.000", provider: "MOBIFONE", priceMinor: 200_000}
  ],
  FLIGHT: [
    {id: "vn-hcm-han-101", name: "VN101 TP.HCM → Hà Nội", provider: "VIETNAM_AIRLINES", priceMinor: 1_850_000},
    {id: "vj-hcm-dad-202", name: "VJ202 TP.HCM → Đà Nẵng", provider: "VIETJET", priceMinor: 990_000}
  ],
  MOVIE: [
    {id: "cgv-movie-1900", name: "CGV – Suất 19:00", provider: "CGV", priceMinor: 120_000},
    {id: "lotte-movie-2030", name: "Lotte – Suất 20:30", provider: "LOTTE", priceMinor: 110_000}
  ],
  HOTEL: [
    {id: "hotel-danang-deluxe", name: "Da Nang Deluxe – 1 đêm", provider: "TNBANK_TRAVEL", priceMinor: 1_400_000},
    {id: "hotel-dalat-standard", name: "Da Lat Standard – 1 đêm", provider: "TNBANK_TRAVEL", priceMinor: 850_000}
  ],
  ECOMMERCE: [
    {id: "shop-headphones", name: "Tai nghe Bluetooth", provider: "TNBANK_SHOP", priceMinor: 650_000},
    {id: "shop-powerbank", name: "Pin dự phòng 20.000mAh", provider: "TNBANK_SHOP", priceMinor: 790_000}
  ]
});

export const BILL_PROVIDERS = Object.freeze([
  {id: "EVNHCMC", type: "ELECTRICITY", name: "EVN HCMC"},
  {id: "EVNHANOI", type: "ELECTRICITY", name: "EVN Hà Nội"},
  {id: "SAWACO", type: "WATER", name: "SAWACO"},
  {id: "HAWACOM", type: "WATER", name: "Nước sạch Hà Nội"}
]);

export function lookupDemoBill(providerId, customerCode) {
  const provider = BILL_PROVIDERS.find((item) => item.id === String(providerId || "").toUpperCase());
  const code = String(customerCode || "").trim().toUpperCase();
  if (!provider || !/^[A-Z0-9-]{6,24}$/.test(code)) throw new Error("bill lookup input is invalid");
  let hash = 0;
  for (const character of `${provider.id}:${code}`) hash = (hash * 31 + character.charCodeAt(0)) >>> 0;
  return {providerId: provider.id, providerName: provider.name, customerCode: code,
    customerName: `KHACH HANG ${code.slice(-4)}`, period: "11/2026",
    amountMinor: 100_000 + (hash % 19) * 25_000, currency: "VND", status: "UNPAID"};
}

export function validateUtilityOrder(data) {
  const requestId = String(data?.requestId || "").trim();
  const sourceAccountId = String(data?.sourceAccountId || "").trim();
  const category = String(data?.category || "").trim().toUpperCase();
  const itemId = String(data?.itemId || "").trim();
  const targetReference = String(data?.targetReference || "").trim();
  if (!REQUEST_ID.test(requestId) || !sourceAccountId || sourceAccountId.length > 128) throw new Error("order identity is invalid");
  if (!["BILL", ...Object.keys(UTILITY_CATALOG)].includes(category)) throw new Error("utility category is invalid");
  if (!itemId || itemId.length > 100 || targetReference.length < 3 || targetReference.length > 100) {
    throw new Error("utility item or target is invalid");
  }
  const amountMinor = Number(data?.amountMinor);
  if (!Number.isSafeInteger(amountMinor) || amountMinor <= 0 || amountMinor > 50_000_000) throw new Error("utility amount is invalid");
  return {requestId, sourceAccountId, category, itemId, targetReference, amountMinor, currency: "VND"};
}

export function utilityLedgerTotal(entries) {
  return entries.reduce((sum, entry) => sum + (entry.direction === "CREDIT" ? 1 : -1) * entry.amountMinor, 0);
}
/* eslint-enable max-len */
