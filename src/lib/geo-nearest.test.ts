import test from "node:test";
import assert from "node:assert/strict";
import {
    buildGoogleMapsDirectionsUrl,
    formatDistanceLabel,
    haversineKm,
    isValidSriLankaCoord,
    resolveEffectivePostalCode,
    selectNearestOffices,
    type GeoOfficeCandidate,
} from "./geo-nearest";

test("isValidSriLankaCoord validates Sri Lanka bounding box and rejects overseas coordinates", () => {
    assert.equal(isValidSriLankaCoord(9.376936, 80.376604), true); // Karachchi, Kilinochchi
    assert.equal(isValidSriLankaCoord(6.93334, 79.85659), true); // Colombo
    assert.equal(isValidSriLankaCoord(5.9485, 80.5353), true); // Matara / Dondra
    assert.equal(isValidSriLankaCoord(24.8607, 67.0011), false); // Karachi, Pakistan
    assert.equal(isValidSriLankaCoord(51.5074, -0.1278), false); // London
    assert.equal(isValidSriLankaCoord(null, null), false);
    assert.equal(isValidSriLankaCoord(NaN, 80.0), false);
});

test("haversineKm computes accurate great-circle distance in Sri Lanka", () => {
    // Colombo (6.9271, 79.8612) to Kandy (7.2906, 80.6337) is ~94.3 km straight-line
    const km = haversineKm(6.9271, 79.8612, 7.2906, 80.6337);
    assert.ok(km > 92 && km < 97, `Expected ~94km, got ${km}`);
    assert.equal(haversineKm(9.37, 80.37, 9.37, 80.37), 0);
});

test("selectNearestOffices guarantees nearest, nearest_delivery (coded), and nearest_main in Top-5", () => {
    const candidates: GeoOfficeCandidate[] = [
        // 5 very close non-delivery Sub POs without postal codes
        ...Array.from({ length: 5 }, (_, i) => ({
            id: `sub-${i}`,
            slug: `sub-${i}`,
            name: `Close Sub ${i}`,
            postalCode: "",
            type: "Sub Post Office",
            delivery: "No",
            division: "Kilinochchi",
            latitude: 9.377 + (i + 1) * 0.002,
            longitude: 80.377,
            coordPrecision: "VILLAGE_CENTROID",
        })),
        // Delivery Sub PO with postcode 2.5km away
        {
            id: "deliv-1",
            slug: "uruthirapuram",
            name: "Uruthirapuram",
            postalCode: "42502",
            type: "Sub Post Office",
            delivery: "Yes",
            division: "Kilinochchi",
            latitude: 9.393,
            longitude: 80.354,
            coordPrecision: "VILLAGE_CENTROID",
        },
        // Main PO 4km away
        {
            id: "main-1",
            slug: "kilinochchi",
            name: "Kilinochchi",
            postalCode: "42400",
            type: "Post Office",
            delivery: "Yes",
            division: "Kilinochchi",
            latitude: 9.3935,
            longitude: 80.4077,
            coordPrecision: "EXACT_POI",
        },
        // RMSC sorting hub (must be excluded from public counter nearest list)
        {
            id: "rmsc-1",
            slug: "kilinochchi-rmsc",
            name: "Kilinochchi RMSC",
            postalCode: "42400",
            type: "RMSC / Sorting Hub",
            delivery: "No",
            division: "Kilinochchi",
            latitude: 9.3769,
            longitude: 80.3766,
            coordPrecision: "EXACT_POI",
        },
    ];

    const top5 = selectNearestOffices(9.3769, 80.3766, candidates, { limit: 5 });
    assert.equal(top5.length, 5);
    assert.equal(top5[0].roles.includes("nearest"), true, "First item must carry the 'nearest' role");
    assert.equal(
        top5.some((o) => o.slug === "uruthirapuram" && o.roles.includes("nearest_delivery")),
        true,
        "Nearest delivery PO with postcode must be guaranteed in Top-5"
    );
    assert.equal(
        top5.some((o) => o.slug === "kilinochchi" && o.roles.includes("nearest_main")),
        true,
        "Nearest Main PO must be guaranteed in Top-5"
    );
    assert.equal(
        top5.some((o) => o.slug === "kilinochchi-rmsc"),
        false,
        "RMSC sorting hubs must be excluded from public nearest results"
    );
});

test("selectNearestOffices filters APPROX_CONTROLLING fallback pins when verified offices exist nearby", () => {
    const candidates: GeoOfficeCandidate[] = [
        {
            id: "approx-1",
            slug: "approx-spo",
            name: "Approx SPO",
            postalCode: "",
            type: "Sub Post Office",
            delivery: "No",
            latitude: 9.3769,
            longitude: 80.3766,
            coordPrecision: "APPROX_CONTROLLING",
        },
        {
            id: "ver-1",
            slug: "verified-po-1",
            name: "Verified PO 1",
            postalCode: "42400",
            type: "Post Office",
            delivery: "Yes",
            latitude: 9.3935,
            longitude: 80.4077,
            coordPrecision: "EXACT_POI",
        },
        {
            id: "ver-2",
            slug: "verified-po-2",
            name: "Verified PO 2",
            postalCode: "42502",
            type: "Sub Post Office",
            delivery: "Yes",
            latitude: 9.393,
            longitude: 80.354,
            coordPrecision: "VILLAGE_CENTROID",
        },
        {
            id: "ver-3",
            slug: "verified-po-3",
            name: "Verified PO 3",
            postalCode: "42413",
            type: "Sub Post Office",
            delivery: "No",
            latitude: 9.399,
            longitude: 80.409,
            coordPrecision: "VILLAGE_CENTROID",
        },
    ];

    const top3 = selectNearestOffices(9.3769, 80.3766, candidates, { limit: 3 });
    assert.equal(top3.some((o) => o.slug === "approx-spo"), false);
    assert.equal(top3[0].slug, "verified-po-2");
});

test("formatDistanceLabel and buildGoogleMapsDirectionsUrl format cleanly across locales", () => {
    assert.equal(formatDistanceLabel(0.32, "en"), "300 m");
    assert.equal(formatDistanceLabel(3.14, "en"), "3.1 km");
    assert.equal(formatDistanceLabel(14.8, "en"), "15 km");
    assert.equal(formatDistanceLabel(3.1, "si"), "කි.මී. 3.1");
    assert.equal(formatDistanceLabel(3.1, "ta"), "3.1 கி.மீ");

    const url = buildGoogleMapsDirectionsUrl(9.3935, 80.4077, 9.3769, 80.3766);
    assert.ok(url.startsWith("https://www.google.com/maps/dir/?"));
    assert.ok(url.includes("destination=9.393500%2C80.407700"));
    assert.ok(url.includes("origin=9.376900%2C80.376600"));
});

test("selectNearestOffices & resolveEffectivePostalCode honor #1 SPO's controlling delivery office (Elagolla -> Heeressagala + Kandy 20000, not Uda Peradeniya 20404)", () => {
    const candidates: GeoOfficeCandidate[] = [
        {
            id: "heeressagala",
            slug: "heeressagala",
            name: "Heeressagala",
            postalCode: "",
            type: "Sub Post Office",
            delivery: "No",
            division: "Kandy (North)",
            latitude: 7.258952,
            longitude: 80.617874,
            coordPrecision: "VILLAGE_CENTROID",
            controllingOffice: { id: "kandy", slug: "kandy-20000", name: "Kandy", postalCode: "20000", shortCode: "KY" },
        },
        {
            id: "uda-peradeniya",
            slug: "uda-peradeniya-20404",
            name: "Uda Peradeniya",
            postalCode: "20404",
            type: "Sub Post Office",
            delivery: "Yes",
            division: "Kandy (South)",
            latitude: 7.249001,
            longitude: 80.614072,
            coordPrecision: "VILLAGE_CENTROID",
            controllingOffice: { id: "peradeniya", slug: "peradeniya-20400", name: "Peradeniya", postalCode: "20400" },
        },
        {
            id: "peradeniya",
            slug: "peradeniya-20400",
            name: "Peradeniya",
            postalCode: "20400",
            type: "Post Office",
            delivery: "Yes",
            division: "Kandy (South)",
            latitude: 7.26546,
            longitude: 80.596092,
            coordPrecision: "EXACT_POI",
        },
        {
            id: "kandy",
            slug: "kandy-20000",
            name: "Kandy",
            postalCode: "20000",
            type: "Post Office",
            delivery: "Yes",
            division: "Kandy (North)",
            latitude: 7.29037,
            longitude: 80.632095,
            coordPrecision: "EXACT_POI",
        },
    ];

    // Elagolla, Gangawata Korale (7.26504, 80.6205)
    const top = selectNearestOffices(7.26504, 80.6205, candidates, { limit: 5 });
    assert.equal(top[0].slug, "heeressagala");
    assert.equal(top[0].roles.includes("nearest"), true);

    const deliveryRole = top.find((o) => o.roles.includes("nearest_delivery"));
    assert.equal(deliveryRole?.slug, "kandy-20000", "Controlling office Kandy 20000 must be delivery parent, not Uda Peradeniya 20404");

    const eff = resolveEffectivePostalCode(top);
    assert.equal(eff?.office.slug, "heeressagala");
    assert.equal(eff?.postalCode, "20000");
    assert.equal(eff?.viaControllingOffice?.name, "Kandy");
});
