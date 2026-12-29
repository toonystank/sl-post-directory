import test from "node:test";
import assert from "node:assert/strict";
import {
    BEARER_TOKEN_PREFIX,
    extractBearerToken,
    generateOpaqueSessionToken,
    generatePasswordResetToken,
    hasBearerAuthorizationHeader,
    hashOpaqueToken,
    parseDeviceName,
} from "./mobile-auth";

test("generateOpaqueSessionToken produces high-entropy prefixed bearer tokens matching SHA-256 hash", () => {
    const a = generateOpaqueSessionToken();
    const b = generateOpaqueSessionToken();
    assert.ok(a.token.startsWith(BEARER_TOKEN_PREFIX));
    assert.ok(a.token.length > 36);
    assert.notEqual(a.token, b.token);
    assert.equal(hashOpaqueToken(a.token), a.tokenHash);
    assert.match(a.tokenHash, /^[0-9a-f]{64}$/);
});

test("generatePasswordResetToken generates unique SHA-256 hashed tokens", () => {
    const r1 = generatePasswordResetToken();
    const r2 = generatePasswordResetToken();
    assert.notEqual(r1.token, r2.token);
    assert.equal(hashOpaqueToken(r1.token), r1.tokenHash);
});

test("extractBearerToken handles Bearer headers case-insensitively and rejects non-Bearer schemes", () => {
    const req1 = new Request("http://localhost/api/test", {
        headers: { Authorization: "Bearer lpd_abc123" },
    });
    assert.equal(hasBearerAuthorizationHeader(req1), true);
    assert.equal(extractBearerToken(req1), "lpd_abc123");

    const req2 = new Request("http://localhost/api/test", {
        headers: { authorization: "Basic dXNlcjpwYXNz" },
    });
    assert.equal(hasBearerAuthorizationHeader(req2), false);
    assert.equal(extractBearerToken(req2), null);
});

test("parseDeviceName builds readable Web and Android labels", () => {
    assert.equal(parseDeviceName("", "ANDROID", "Samsung Galaxy S24"), "Samsung Galaxy S24");
    assert.equal(
        parseDeviceName(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36",
            "WEB"
        ),
        "Chrome on Windows"
    );
    assert.ok(
        parseDeviceName("Mozilla/5.0 (Linux; Android 14; Pixel 8)", "ANDROID").includes("Pixel 8")
    );
});
