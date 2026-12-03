/* eslint-disable max-len */
const REQUEST_ID = /^[A-Za-z0-9_-]{16,64}$/;

export const UTILITY_CATALOG = Object.freeze({
  MOBILE_TOPUP: [
    {id: "topup-10", name: "10.000đ", provider: "Nạp tiền điện thoại", priceMinor: 10_000, badge: ""},
    {id: "topup-20", name: "20.000đ", provider: "Nạp tiền điện thoại", priceMinor: 20_000, badge: ""},
    {id: "topup-50", name: "50.000đ", provider: "Nạp tiền điện thoại", priceMinor: 50_000, badge: ""},
    {id: "topup-100", name: "100.000đ", provider: "Nạp tiền điện thoại", priceMinor: 100_000, badge: ""},
    {id: "topup-200", name: "200.000đ", provider: "Nạp tiền điện thoại", priceMinor: 200_000, badge: ""},
    {id: "topup-500", name: "500.000đ", provider: "Nạp tiền điện thoại", priceMinor: 500_000, badge: ""}
  ],
  FLIGHT: [
    {id: "vn-hcm-han-101", name: "VN101 TP.HCM → Hà Nội", provider: "Vietnam Airlines", priceMinor: 1_850_000,
      departAt: "08:30", arriveAt: "10:40", duration: "2 giờ 10 phút", baggage: "12kg xách tay"},
    {id: "vj-hcm-dad-202", name: "VJ202 TP.HCM → Đà Nẵng", provider: "VietJet Air", priceMinor: 990_000,
      departAt: "11:15", arriveAt: "12:40", duration: "1 giờ 25 phút", baggage: "7kg xách tay"},
    {id: "qh-hcm-pqc-305", name: "QH305 TP.HCM → Phú Quốc", provider: "Bamboo Airways", priceMinor: 1_190_000,
      departAt: "14:20", arriveAt: "15:25", duration: "1 giờ 05 phút", baggage: "7kg xách tay"}
  ],
  MOVIE: [
    {id: "cgv-movie-1900", name: "Hành Trình Ánh Sao • 19:00", provider: "CGV Vincom", priceMinor: 120_000,
      room: "Cinema 4", format: "2D • Phụ đề"},
    {id: "lotte-movie-2030", name: "Điệp Vụ Cuối Cùng • 20:30", provider: "Lotte Cinema", priceMinor: 110_000,
      room: "Cinema 2", format: "2D • Phụ đề"},
    {id: "galaxy-movie-1815", name: "Thành Phố Mộng Mơ • 18:15", provider: "Galaxy Cinema", priceMinor: 105_000,
      room: "Cinema 6", format: "2D • Lồng tiếng"}
  ],
  HOTEL: [
    {id: "hotel-danang-deluxe", name: "Soleil Đà Nẵng • Deluxe", provider: "TNBANK Travel", priceMinor: 1_400_000,
      rating: "4.8", amenities: "Biển • Hồ bơi • Bữa sáng"},
    {id: "hotel-dalat-standard", name: "Pine Hill Đà Lạt • Standard", provider: "TNBANK Travel", priceMinor: 850_000,
      rating: "4.6", amenities: "Trung tâm • Bữa sáng"},
    {id: "hotel-phuquoc-villa", name: "Azure Phú Quốc • Garden Villa", provider: "TNBANK Travel", priceMinor: 2_250_000,
      rating: "4.9", amenities: "Bãi biển • Đưa đón • Bữa sáng"}
  ],
  ECOMMERCE: [
    {id: "shop-headphones", name: "Tai nghe Bluetooth AirBeat", provider: "TNBANK Shop", priceMinor: 650_000,
      rating: "4.8", stock: 25},
    {id: "shop-powerbank", name: "Pin dự phòng 20.000mAh", provider: "TNBANK Shop", priceMinor: 790_000,
      rating: "4.7", stock: 18},
    {id: "shop-watch", name: "Đồng hồ thông minh Nova S", provider: "TNBANK Shop", priceMinor: 1_590_000,
      rating: "4.9", stock: 12}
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
  const paymentMethod = String(data?.paymentMethod || "TNBANK_ACCOUNT").trim().toUpperCase();
  if (!REQUEST_ID.test(requestId) || sourceAccountId.length > 128 ||
      !["TNBANK_ACCOUNT", "VNPAY"].includes(paymentMethod) ||
      (paymentMethod === "TNBANK_ACCOUNT" && !sourceAccountId)) throw new Error("order identity is invalid");
  if (!["BILL", ...Object.keys(UTILITY_CATALOG)].includes(category)) throw new Error("utility category is invalid");
  if (!itemId || itemId.length > 100 || targetReference.length < 3 || targetReference.length > 100) {
    throw new Error("utility item or target is invalid");
  }
  const amountMinor = Number(data?.amountMinor);
  if (!Number.isSafeInteger(amountMinor) || amountMinor <= 0 || amountMinor > 50_000_000) throw new Error("utility amount is invalid");
  return {requestId, sourceAccountId, category, itemId, targetReference, amountMinor,
    paymentMethod, currency: "VND"};
}

export function quoteCatalogItem(categoryValue, itemIdValue, targetReferenceValue) {
  const category = String(categoryValue || "").trim().toUpperCase();
  const itemId = String(itemIdValue || "").trim();
  const targetReference = String(targetReferenceValue || "").trim();
  const item = (UTILITY_CATALOG[category] || []).find((candidate) => candidate.id === itemId);
  if (!item) throw new Error("catalog item is invalid");
  let units = 1;
  if (category === "MOVIE") {
    const match = targetReference.match(/(?:^|;)SEATS:([A-Z][0-9]{1,2}(?:,[A-Z][0-9]{1,2})*)/i);
    if (!match) throw new Error("movie seats are required");
    units = new Set(match[1].toUpperCase().split(",")).size;
    if (units < 1 || units > 8) throw new Error("movie seat count is invalid");
  } else if (category === "HOTEL") {
    const match = targetReference.match(/(?:^|;)NIGHTS:([0-9]{1,2})(?:;|$)/i);
    units = match ? Number(match[1]) : 0;
    if (units < 1 || units > 30) throw new Error("hotel nights are invalid");
    const checkin = referenceDate(targetReference, "CHECKIN");
    const checkout = referenceDate(targetReference, "CHECKOUT");
    if (!checkin || !checkout || checkout <= checkin ||
        Math.round((checkout - checkin) / 86_400_000) !== units) {
      throw new Error("hotel date range is invalid");
    }
  } else if (category === "ECOMMERCE") {
    const match = targetReference.match(/(?:^|;)QTY:([0-9]{1,2})(?:;|$)/i);
    units = match ? Number(match[1]) : 0;
    if (units < 1 || units > 10 || units > Number(item.stock || 10)) throw new Error("shopping quantity is invalid");
  } else if (category === "FLIGHT") {
    const match = targetReference.match(/(?:^|;)PASSENGERS:([0-9])(?:;|$)/i);
    units = match ? Number(match[1]) : 0;
    if (units < 1 || units > 9) throw new Error("flight passenger count is invalid");
    const departure = referenceDate(targetReference, "DATE");
    const route = targetReference.toUpperCase().match(/(?:^|;)([A-Z]{3})\s*(?:-|\u2192|>)\s*([A-Z]{3})(?:;|$)/);
    if (!departure || !route || route[1] === route[2]) throw new Error("flight route or date is invalid");
  }
  return {...item, units, amountMinor: item.priceMinor * units};
}

function referenceDate(reference, field) {
  const match = String(reference || "").match(new RegExp(`(?:^|;)${field}:([^;]+)(?:;|$)`, "i"));
  if (!match) return 0;
  const value = match[1].trim();
  const display = value.match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
  const iso = value.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  const year = Number(display ? display[3] : iso?.[1]);
  const month = Number(display ? display[2] : iso?.[2]);
  const day = Number(display ? display[1] : iso?.[3]);
  if (!year || !month || !day) return 0;
  const timestamp = Date.UTC(year, month - 1, day);
  const parsed = new Date(timestamp);
  if (parsed.getUTCFullYear() !== year || parsed.getUTCMonth() !== month - 1 || parsed.getUTCDate() !== day) return 0;
  const now = new Date();
  const today = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate());
  return timestamp < today ? 0 : timestamp;
}

export function buildMovieSeatCatalog(showId) {
  const seed = [...String(showId || "")].reduce((sum, value) => sum + value.charCodeAt(0), 0);
  const seats = [];
  for (let rowIndex = 0; rowIndex < 6; rowIndex += 1) {
    const row = String.fromCharCode(65 + rowIndex);
    for (let column = 1; column <= 8; column += 1) {
      const code = `${row}${column}`;
      const occupied = (seed + rowIndex * 11 + column * 7) % 13 === 0;
      let type = rowIndex >= 4 ? "VIP" : "STANDARD";
      if (rowIndex === 0 && column === 1) type = "ACCESSIBLE";
      if (rowIndex === 5 && column >= 5) type = "COUPLE";
      seats.push({code, type, status: occupied ? "OCCUPIED" : "AVAILABLE"});
    }
  }
  return seats;
}

export function utilityLedgerTotal(entries) {
  return entries.reduce((sum, entry) => sum + (entry.direction === "CREDIT" ? 1 : -1) * entry.amountMinor, 0);
}
/* eslint-enable max-len */
