/* global AbortController, setTimeout, clearTimeout */
/* eslint-disable max-len */
const EARTH_RADIUS_METERS = 6_371_000;

export function validateCoordinate(latitude, longitude) {
  const lat = Number(latitude); const lon = Number(longitude);
  if (!Number.isFinite(lat) || !Number.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
    throw new Error("coordinate is invalid");
  }
  return {latitude: lat, longitude: lon};
}

export function haversineMeters(left, right) {
  const radians = (value) => value * Math.PI / 180;
  const lat1 = radians(left.latitude); const lat2 = radians(right.latitude);
  const deltaLat = lat2 - lat1; const deltaLon = radians(right.longitude - left.longitude);
  const a = Math.sin(deltaLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) ** 2;
  return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a));
}

export function nearestCandidates(origin, branches, limit = 3) {
  return branches.map((branch) => ({...branch, straightLineMeters: Math.round(haversineMeters(origin, branch))}))
      .sort((a, b) => a.straightLineMeters - b.straightLineMeters).slice(0, limit);
}

export function decodePolyline6(encoded) {
  const points = []; let index = 0; let latitude = 0; let longitude = 0;
  while (index < encoded.length) {
    const decode = () => {
      let result = 0; let shift = 0; let value;
      do { value = encoded.charCodeAt(index++) - 63; result |= (value & 0x1f) << shift; shift += 5; }
      while (value >= 0x20 && index <= encoded.length);
      return result & 1 ? ~(result >> 1) : result >> 1;
    };
    latitude += decode(); longitude += decode();
    points.push({latitude: latitude / 1e6, longitude: longitude / 1e6});
  }
  return points;
}

export async function fetchWalkingRoute(baseUrl, origin, destination, fetchImpl = fetch) {
  const controller = new AbortController(); const timer = setTimeout(() => controller.abort(), 8_000);
  try {
    const response = await fetchImpl(`${baseUrl.replace(/\/$/, "")}/route`, {
      method: "POST", signal: controller.signal,
      headers: {"Content-Type": "application/json", "X-Client-Id": "tnbank-mobile-final-project"},
      body: JSON.stringify({locations: [{lat: origin.latitude, lon: origin.longitude},
        {lat: destination.latitude, lon: destination.longitude}], costing: "pedestrian", units: "kilometers"})
    });
    if (!response.ok) throw new Error(`route provider returned ${response.status}`);
    const payload = await response.json(); const summary = payload.trip?.summary;
    const shape = payload.trip?.legs?.[0]?.shape;
    if (!summary || !shape || !Number.isFinite(Number(summary.length))) throw new Error("route response is invalid");
    return {distanceMeters: Math.round(Number(summary.length) * 1000),
      durationSeconds: Math.round(Number(summary.time)), polyline: decodePolyline6(shape), travelMode: "WALK"};
  } finally { clearTimeout(timer); }
}

export function selectShortestWalkingRoute(routes) {
  const valid = routes.filter((item) => item.route && Number.isFinite(item.route.distanceMeters));
  if (!valid.length) throw new Error("no walking route is available");
  return valid.reduce((best, item) => item.route.distanceMeters < best.route.distanceMeters ? item : best);
}
/* eslint-enable max-len */
