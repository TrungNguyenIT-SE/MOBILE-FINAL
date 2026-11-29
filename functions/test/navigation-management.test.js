import test from "node:test";
import assert from "node:assert/strict";
import {decodePolyline6, fetchWalkingRoute, haversineMeters, nearestCandidates,
  selectShortestWalkingRoute, validateCoordinate} from "../navigation-management.js";

test("coordinate and haversine calculations are bounded", () => {
  assert.deepEqual(validateCoordinate("10.77", "106.70"), {latitude: 10.77, longitude: 106.70});
  assert.throws(() => validateCoordinate(91, 0));
  assert.ok(haversineMeters({latitude: 10.77, longitude: 106.70},
      {latitude: 10.78, longitude: 106.70}) > 1000);
});

test("preselection uses straight line only to limit route candidates", () => {
  const selected = nearestCandidates({latitude: 0, longitude: 0}, [
    {id: "far", latitude: 1, longitude: 1}, {id: "near", latitude: 0.01, longitude: 0},
    {id: "mid", latitude: 0.1, longitude: 0}, {id: "fourth", latitude: 0.2, longitude: 0}
  ], 3);
  assert.deepEqual(selected.map((item) => item.id), ["near", "mid", "fourth"]);
});

test("final branch selection uses walking route distance", () => {
  const chosen = selectShortestWalkingRoute([
    {branch: {id: "straight-nearest"}, route: {distanceMeters: 1700}},
    {branch: {id: "walk-nearest"}, route: {distanceMeters: 1200}}
  ]);
  assert.equal(chosen.branch.id, "walk-nearest");
});

test("Valhalla adapter explicitly requests pedestrian route and decodes shape", async () => {
  let request;
  const fakeFetch = async (url, options) => { request = {url, options}; return new Response(JSON.stringify({
    trip: {summary: {length: 1.25, time: 900}, legs: [{shape: "??_c`|@_c`|@"}]}
  }), {status: 200}); };
  const route = await fetchWalkingRoute("https://route.test", {latitude: 0, longitude: 0},
      {latitude: 1, longitude: 1}, fakeFetch);
  assert.equal(JSON.parse(request.options.body).costing, "pedestrian");
  assert.equal(route.travelMode, "WALK"); assert.equal(route.distanceMeters, 1250);
  assert.ok(decodePolyline6("??").length === 1);
});
