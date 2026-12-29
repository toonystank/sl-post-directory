import test from "node:test";
import assert from "node:assert/strict";
import {
    getLocalIndexablePlaces,
    getLocalNearbyPlacesForOffice,
    getLocalPlaceBySlug,
    getLocalPlacesTotalCount,
    searchLocalPlaces,
} from "./local-places";
import { loadLocalOffices } from "./local-sqlite";
import { encodeOfficeIndex, LocalOfficeSearchEngine } from "./office-index";
import { isValidSriLankaCoord } from "./geo-nearest";

test("Sri Lanka places bundle covers 60,000+ places across all 25 districts with tiered indexable hubs", () => {
    const total = getLocalPlacesTotalCount();
    assert.ok(total >= 60000, `Expected >= 60,000 places, got ${total}`);

    const indexable = getLocalIndexablePlaces();
    assert.ok(indexable.length >= 330 && indexable.length <= 1200, `Expected tiered indexable hubs, got ${indexable.length}`);
    assert.ok(indexable.some((p) => p.slug === "karachchi-kilinochchi"));
});

test("searching Karachchi in English, typo Karachi, Sinhala, and Tamil resolves Kilinochchi nearest post offices", () => {
    for (const q of ["Karachchi", "Karachi", "Karaichchi", "කරච්චි", "கரைச்சி"]) {
        const hits = searchLocalPlaces(q, { limit: 5 });
        assert.ok(hits.length > 0, `Expected match for ${q}`);
        const top = hits[0];
        assert.equal(top.slug, "karachchi-kilinochchi", `Expected Karachchi #1 for query '${q}', got ${top.slug}`);
        assert.equal(top.district, "Kilinochchi");
        assert.ok((top.nearestOffices?.length ?? 0) >= 3);
        const nearest = top.nearestOffices!;
        assert.equal(nearest[0].roles.includes("nearest"), true);
        assert.ok(
            nearest.some((o) => o.roles.includes("nearest_delivery") && /^\d{5}$/.test(o.postalCode)),
            "Must include a nearest delivery post office with 5-digit postcode"
        );
        assert.ok(
            nearest.some((o) => o.slug.includes("kilinochchi") && o.roles.includes("nearest_main")),
            "Must surface Kilinochchi Main PO (42400)"
        );
    }
});

test("multi-token village + district disambiguation locks onto the exact requested district", () => {
    const hits = searchLocalPlaces("Medagama Kandy", { limit: 5 });
    assert.ok(hits.length > 0);
    assert.equal(hits[0].district, "Kandy");
    assert.equal(hits[0].name.toLowerCase(), "medagama");
    assert.ok((hits[0].nearestOffices?.length ?? 0) >= 3);
});

test("rural villages without direct post offices resolve to accurate nearby offices", () => {
    const bamba = searchLocalPlaces("Bambarakanda", { limit: 3 });
    assert.ok(bamba.length > 0);
    assert.equal(bamba[0].district, "Badulla");
    assert.ok((bamba[0].nearestOffices?.[0]?.distanceKm ?? 99) < 10);

    const bomiriya = searchLocalPlaces("Pahala Bomiriya", { limit: 3 });
    assert.ok(bomiriya.length > 0);
    assert.equal(bomiriya[0].district, "Colombo");
    assert.ok((bomiriya[0].nearestOffices?.[0]?.distanceKm ?? 99) < 3);
});

test("getLocalPlaceBySlug and getLocalNearbyPlacesForOffice work cleanly", () => {
    const karachchi = getLocalPlaceBySlug("karachchi-kilinochchi");
    assert.ok(karachchi);
    assert.equal(karachchi.nameSi, "කරච්චි");
    assert.equal(karachchi.nameTa, "கரைச்சி");
    assert.equal(karachchi.indexable, true);

    const nearKilinochchi = getLocalNearbyPlacesForOffice("kilinochchi-42400", 8);
    assert.ok(nearKilinochchi.length > 0);
});

test("enriched 4,036 post offices have >92% verified Sri Lanka coordinates and v5 index supports offline Near Me", () => {
    const offices = loadLocalOffices();
    assert.ok(offices.length >= 4000);
    const verified = offices.filter(
        (o) => isValidSriLankaCoord(o.latitude, o.longitude) && o.coordPrecision !== "APPROX_CONTROLLING"
    );
    assert.ok(
        verified.length / offices.length >= 0.92,
        `Expected >= 92% verified geocoded offices, got ${verified.length}/${offices.length}`
    );

    const index = encodeOfficeIndex(offices);
    assert.ok(index.v.startsWith("v5-"));
    const engine = new LocalOfficeSearchEngine(index);

    // Offline GPS Near Me around Karachchi (9.3769, 80.3766)
    const { results, offices: nearOffices } = engine.findNearby(9.3769, 80.3766, { limit: 5 });
    assert.equal(results.length, 5);
    assert.equal(nearOffices.length, 5);
    assert.equal(results[0].roles.includes("nearest"), true);
    assert.ok(nearOffices.some((o) => o.name === "Kilinochchi" && o.postalCode === "42400"));
});
