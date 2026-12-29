import test from "node:test";
import assert from "node:assert/strict";
import {
    boundedDamerauLevenshtein,
    generateSqlSearchVariants,
    toSriLankanPhonetic,
    toSriLankanPhoneticLoose,
} from "./office-search";
import {
    encodeOfficeIndex,
    LocalOfficeSearchEngine,
    type OfficeIndexSourceRecord,
} from "./office-index";
import {
    autocompleteLocalOffices,
    loadLocalOffices,
    queryLocalOffices,
} from "./local-sqlite";
import { searchOfflineOfficesCache, saveOfficesToOfflineCache, type StorageLike } from "./pwa";

test("Sri Lankan phonetic normalizers unify v/w, aspiration, geminates, and vowel/nasal drift", () => {
    // Strict phonetic equality
    assert.equal(toSriLankanPhonetic("Velamboda"), toSriLankanPhonetic("Welamboda"));
    assert.equal(toSriLankanPhonetic("velimada"), toSriLankanPhonetic("Welimada"));
    assert.equal(toSriLankanPhonetic("vattala"), toSriLankanPhonetic("Wattala"));
    assert.equal(toSriLankanPhonetic("weyangoda"), toSriLankanPhonetic("Veyangoda"));
    assert.equal(toSriLankanPhonetic("kaluthara"), toSriLankanPhonetic("Kalutara"));
    assert.equal(toSriLankanPhonetic("hambanthota"), toSriLankanPhonetic("Hambantota"));
    assert.equal(toSriLankanPhonetic("rathnapura"), toSriLankanPhonetic("Ratnapura"));
    assert.equal(toSriLankanPhonetic("mathara"), toSriLankanPhonetic("Matara"));
    assert.equal(toSriLankanPhonetic("matugama"), toSriLankanPhonetic("Mathugama"));
    assert.equal(toSriLankanPhonetic("bataramulla"), toSriLankanPhonetic("Battaramulla"));
    assert.equal(toSriLankanPhonetic("jafna"), toSriLankanPhonetic("Jaffna"));
    assert.equal(toSriLankanPhonetic("chavakacheri"), toSriLankanPhonetic("Chavakachcheri"));
    assert.equal(toSriLankanPhonetic("kattankudi"), toSriLankanPhonetic("Kattankudy"));
    assert.equal(toSriLankanPhonetic("peradenya"), toSriLankanPhonetic("Peradeniya"));
    assert.equal(toSriLankanPhonetic("trincomale"), toSriLankanPhonetic("Trincomalee"));
    assert.equal(toSriLankanPhonetic("nuvara eliya"), toSriLankanPhonetic("Nuwara-Eliya"));

    // Loose phonetic equality (a/e drift & prenasalized stops)
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("dehiwela")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Dehiwala"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("wellawatta")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Wallawatta"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("tangalla")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Tangalle"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("kegala")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Kegalle"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("malabe")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Malambe"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("kiribathkumbura")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Kiribathkubura"))
    );
    assert.equal(
        toSriLankanPhoneticLoose(toSriLankanPhonetic("heerassagala")),
        toSriLankanPhoneticLoose(toSriLankanPhonetic("Heeressagala"))
    );
});

test("boundedDamerauLevenshtein treats adjacent transpositions as distance 1", () => {
    assert.equal(boundedDamerauLevenshtein("knady", "kandy", 2), 1);
    assert.equal(boundedDamerauLevenshtein("welabmoda", "welamboda", 2), 1);
    assert.equal(boundedDamerauLevenshtein("colobmo", "colombo", 2), 1);
    assert.equal(boundedDamerauLevenshtein("kandy", "jaffna", 2), 3);
});

test("LocalOfficeSearchEngine detects 'welamboda' when user types 'velamboda' (both single-entry and dual-entry)", () => {
    // Scenario 1: Only Welamboda exists in dataset
    const onlyWelamboda: OfficeIndexSourceRecord[] = [
        {
            id: "w-1",
            slug: "welamboda-20640",
            name: "Welamboda",
            postalCode: "20640",
            fields: [
                { name: "Type", value: "Post Office" },
                { name: "Division", value: "Kandy (South)" },
            ],
        },
        {
            id: "k-1",
            slug: "kandy-20000",
            name: "Kandy",
            postalCode: "20000",
            fields: [
                { name: "Type", value: "Post Office" },
                { name: "Division", value: "Kandy (North)" },
            ],
        },
    ];
    const singleEngine = new LocalOfficeSearchEngine(encodeOfficeIndex(onlyWelamboda));

    const singleRes = singleEngine.query({ q: "velamboda" });
    assert.equal(singleRes.offices[0]?.name, "Welamboda");
    assert.equal(singleRes.suggestions?.[0]?.term, "Welamboda");
    assert.equal(singleRes.suggestions?.[0]?.kind, "did_you_mean");

    const singlePrefix = singleEngine.autocompleteRich("velam", "all", 5);
    assert.equal(singlePrefix[0]?.queryValue, "Welamboda");
    assert.equal(singlePrefix[0]?.isCorrection, true);

    // OCR PlaceDictionary also finds Welamboda from "velamboda" across v/w bucket boundary
    const dict = singleEngine.getPlaceDictionary();
    const ocrHits = dict.findFuzzy("velamboda", 1);
    assert.equal(ocrHits[0]?.record.name, "Welamboda");

    // Scenario 2: Both Velamboda and Welamboda exist
    const dualEngine = new LocalOfficeSearchEngine(
        encodeOfficeIndex([
            ...onlyWelamboda,
            {
                id: "v-1",
                slug: "velamboda-20640",
                name: "Velamboda",
                postalCode: "20640",
                fields: [
                    { name: "Type", value: "Post Office" },
                    { name: "Division", value: "Kandy (South)" },
                ],
            },
        ])
    );

    const dualRes = dualEngine.query({ q: "velamboda" });
    assert.equal(dualRes.offices[0]?.name, "Velamboda");
    assert.equal(dualRes.offices[1]?.name, "Welamboda");
    assert.equal(dualRes.suggestions?.[0]?.term, "Welamboda");
    assert.equal(dualRes.suggestions?.[0]?.kind, "also_matches");

    const dualAuto = dualEngine.autocompleteRich("velam", "all", 5);
    assert.equal(dualAuto[0]?.queryValue, "Velamboda");
    assert.equal(dualAuto[1]?.queryValue, "Welamboda");
    assert.equal(dualAuto[1]?.isCorrection, true);
});

test("Full 4,036-office directory search handles Sri Lankan spelling variants, prefixes, aliases, and typos accurately", () => {
    const offices = loadLocalOffices();
    const engine = new LocalOfficeSearchEngine(encodeOfficeIndex(offices));

    const expectTop = (q: string, expectedName: string, expectedHintKind?: "did_you_mean" | "also_matches") => {
        const res = engine.query({ q, limit: 5 });
        assert.equal(
            res.offices[0]?.name,
            expectedName,
            `Expected "${q}" -> #1 "${expectedName}", got "${res.offices[0]?.name}"`
        );
        if (expectedHintKind) {
            assert.equal(
                res.suggestions?.[0]?.kind,
                expectedHintKind,
                `Expected "${q}" hint kind "${expectedHintKind}", got ${JSON.stringify(res.suggestions)}`
            );
        }
    };

    // v/w full & partial typing
    expectTop("velamboda", "Velamboda", "also_matches");
    expectTop("welamboda", "Welamboda", "also_matches");
    expectTop("velimada", "Welimada", "did_you_mean");
    expectTop("velim", "Welimada", "did_you_mean");
    expectTop("veligama", "Weligama", "did_you_mean");
    expectTop("velig", "Weligama", "did_you_mean");
    expectTop("vattala", "Wattala", "did_you_mean");
    expectTop("vatt", "Wattala", "did_you_mean");
    expectTop("weyangoda", "Veyangoda", "did_you_mean");
    expectTop("wawuniya", "Vavuniya", "did_you_mean");
    expectTop("moratuva", "Moratuwa", "did_you_mean");
    expectTop("bandaravela", "Bandarawela", "did_you_mean");
    expectTop("navalapitiya", "Nawalapitiya", "did_you_mean");
    expectTop("velisara", "Mahabage-Welisara", "did_you_mean");
    expectTop("walachchenai", "Valaichenai", "did_you_mean");

    // Division-hijack regression fixes (name match beats 100+ division sub-offices!)
    expectTop("kaluthara", "Kalutara", "did_you_mean");
    expectTop("hambanthota", "Hambantota", "did_you_mean");
    expectTop("nuwaraeliya", "Nuwara-Eliya");
    expectTop("ratnapura", "Rathnapura", "did_you_mean");

    // Aspiration, geminates, vowel drift, prenasalization
    expectTop("mathara", "Matara", "did_you_mean");
    expectTop("matugama", "Mathugama", "did_you_mean");
    expectTop("kadawatha", "Kadawata", "did_you_mean");
    expectTop("alutgama", "Aluthgama", "did_you_mean");
    expectTop("dehiwela", "Dehiwala", "did_you_mean");
    expectTop("wellawatta", "Wallawatta", "did_you_mean");
    expectTop("malabe", "Malambe", "did_you_mean");
    expectTop("tangalla", "Tangalle", "did_you_mean");
    expectTop("kegala", "Kegalle", "did_you_mean");
    expectTop("kurunagala", "Kurunegala", "did_you_mean");
    expectTop("kiribathkumbura", "Kiribathkubura", "did_you_mean");
    expectTop("bataramulla", "Battaramulla", "did_you_mean");
    expectTop("chavakacheri", "Chavakachcheri", "did_you_mean");
    expectTop("kattankudi", "Kattankudy", "did_you_mean");

    // Typos & transpositions
    expectTop("knady", "Kandy", "did_you_mean");
    expectTop("negambo", "Negombo", "did_you_mean");
    expectTop("horona", "Horana", "did_you_mean");
    expectTop("puttlam", "Puttalam", "did_you_mean");
    expectTop("welabmoda", "Velamboda", "did_you_mean");

    // Romanized Sinhala/Tamil & Colombo 01–15 zones & noise stripping
    expectTop("meegamuwa", "Negombo", "did_you_mean");
    expectTop("halawatha", "Chilaw", "did_you_mean");
    expectTop("mahanuwara", "Kandy", "did_you_mean");
    expectTop("yapanaya", "Jaffna", "did_you_mean");
    expectTop("madakalapuwa", "Batticaloa", "did_you_mean");
    expectTop("galkissa", "Mount Lavinia", "did_you_mean");
    expectTop("kotte", "Sri Jayawardhanapura", "did_you_mean");
    expectTop("avissawella", "Seethawaka (Awissawella)", "did_you_mean");
    expectTop("colombo 7", "Cinnamon-Gardens", "did_you_mean");
    expectTop("col 06", "Wallawatta", "did_you_mean");
    expectTop("pitakotuwa", "Pettah", "did_you_mean");
    expectTop("kandy gpo", "Kandy");
    expectTop("kandy main", "Kandy");

    // Sinhala & Tamil exact + prefix
    expectTop("මහනුවර", "Kandy");
    expectTop("මහනුව", "Kandy");
    expectTop("වැලඹොඩ", "Welamboda");
    expectTop("மட்டக்களப்பு", "Batticaloa");
});

test("local-sqlite fallback, SQL variant generator, and offline cache share phonetic search parity", () => {
    const sqliteRes = queryLocalOffices({ q: "velimada", limit: 5 });
    assert.equal(sqliteRes.offices[0]?.name, "Welimada");
    assert.equal(sqliteRes.suggestions?.[0]?.term, "Welimada");

    const sqliteAuto = autocompleteLocalOffices("kaluthara", "all");
    assert.equal(sqliteAuto[0], "Kalutara");

    const sqlVarsVel = generateSqlSearchVariants("velamboda");
    assert.ok(sqlVarsVel.includes("velamboda"));
    assert.ok(sqlVarsVel.includes("welamboda"));

    const sqlVarsAlias = generateSqlSearchVariants("meegamuwa");
    assert.ok(sqlVarsAlias.includes("Negombo"));

    // Offline cache search also supports phonetic queries
    const store = new Map<string, string>();
    const mockStorage: StorageLike = {
        getItem: (k) => store.get(k) ?? null,
        setItem: (k, v) => {
            store.set(k, v);
        },
    };
    saveOfficesToOfflineCache(
        [
            {
                id: "off-w",
                slug: "welamboda-20640",
                name: "Welamboda",
                postalCode: "20640",
                services: [],
                fields: [{ name: "Division", value: "Kandy (South)" }],
            },
        ],
        mockStorage
    );
    const offlineHits = searchOfflineOfficesCache({ q: "velamboda" }, mockStorage);
    assert.equal(offlineHits[0]?.name, "Welamboda");
});
