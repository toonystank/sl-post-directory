import test from "node:test";
import assert from "node:assert/strict";
import {
    classifyBarcode,
    detectTrackingQuery,
    getBarcodePrefixLabel,
    getLiveAutoDetectSummary,
    parseBarcodes,
} from "./classifier";
import {
    classifyCodStatus,
    extractSriLankaLocalIpsPostalCode,
    extractUpuFormState,
    parseCodDetailsHtml,
    parseCodSummaryHtml,
    parseSlpHtml,
    parseUpuHtml,
} from "./parsers";
import { formatTrackingTimestamp, resolveTrackingOffice } from "./format";
import { encodeOfficeIndex, LocalOfficeSearchEngine } from "../office-index";
import officesData from "../../data/offices-enriched.json";
import { normalizeCodTrackingResult } from "./status";
import {
    consumeUpuFormSession,
    signUpstreamSessionCookie,
    signUpuFormSession,
    verifyUpstreamSessionCookie,
    verifyUpuFormSession,
} from "./session-token";
import { parseSmartSearchIntent } from "../smart-search";

test("parseBarcodes handles single, comma/space-separated, lowercase, and deduplication", () => {
    const parsed = parseBarcodes("na055922175lk, BF009065544LK BD070817564LK na055922175lk");
    assert.deepEqual(parsed, ["NA055922175LK", "BF009065544LK", "BD070817564LK"]);
});

test("classifyBarcode routes BD, NA/BF, RA/BG, and foreign suffixes accurately", () => {
    assert.equal(classifyBarcode("BD070817564LK"), "cod_only");
    assert.equal(classifyBarcode("BD006749309LK"), "cod_only");
    assert.equal(classifyBarcode("NA055922175LK"), "slp_likely");
    assert.equal(classifyBarcode("BF009065544LK"), "slp_likely");
    assert.equal(classifyBarcode("RA083556964LK"), "cod_then_slp");
    assert.equal(classifyBarcode("BG123456789LK"), "cod_then_slp");
    assert.equal(classifyBarcode("EE123456789US"), "international");
});

test("detectTrackingQuery and parseSmartSearchIntent detect barcodes without colliding with postal codes or countries", () => {
    assert.deepEqual(detectTrackingQuery("BD070817564LK"), ["BD070817564LK"]);
    assert.deepEqual(detectTrackingQuery("track na055922175lk"), ["NA055922175LK"]);
    assert.deepEqual(detectTrackingQuery("20000"), []);
    assert.deepEqual(detectTrackingQuery("Kandy"), []);
    assert.deepEqual(detectTrackingQuery("taiwan 5kg"), []);

    const bdIntent = parseSmartSearchIntent("BD070817564LK");
    assert.ok(bdIntent);
    assert.equal(bdIntent.kind, "tracking");
    assert.equal(bdIntent.primaryBarcode, "BD070817564LK");
    assert.equal(bdIntent.classification, "cod_only");
    assert.equal(bdIntent.trackHref, "/track/BD070817564LK");

    const multiIntent = parseSmartSearchIntent("NA055922175LK, BF009065544LK");
    assert.ok(multiIntent);
    assert.equal(multiIntent.kind, "tracking");
    assert.equal(multiIntent.barcodes.length, 2);
    assert.equal(multiIntent.trackHref, "/track?q=NA055922175LK%2CBF009065544LK");
});

test("parseCodSummaryHtml parses found and not-found rows from New_serch_barcode.php", () => {
    const html = `
    <table class='result-table'>
      <tr><th>Barcode</th><th>Status</th><th>View Details</th></tr>
      <tr>
        <td>BD070817564LK</td>
        <td><span class='status-settled'>Settled</span></td>
        <td>
          <form method='post'>
            <input type='hidden' name='csrf_token' value='tok123'>
            <input type='hidden' name='details_barcode' value='BD070817564LK'>
            <button type='submit'>Details</button>
          </form>
        </td>
      </tr>
      <tr><td>NA055922175LK</td><td colspan='2'>Error: No record found for barcode: NA055922175LK</td></tr>
    </table>`;

    const summary = parseCodSummaryHtml(html);
    assert.equal(summary.rateLimited, false);
    assert.equal(summary.rows.length, 2);
    assert.equal(summary.rows[0].barcode, "BD070817564LK");
    assert.equal(summary.rows[0].found, true);
    assert.equal(summary.rows[0].statusText, "Settled");
    assert.equal(summary.rows[0].detailsCsrfToken, "tok123");
    assert.equal(summary.rows[1].barcode, "NA055922175LK");
    assert.equal(summary.rows[1].found, false);
});

test("parseCodDetailsHtml parses live settled COD detail table", () => {
    const html = `
    <h2 style='text-align:center;'>Details for: BD070817564LK</h2>
    <table class='result-table'>
      <tr><th>Field</th><th>Value</th></tr>
      <tr><td>Barcode</td><td>BD070817564LK</td></tr>
      <tr><td>Status</td><td><span class='status-settled'>Settled</span></td></tr>
      <tr><td>AcceptingPO</td><td>PO Badulla</td></tr>
      <tr><td>DateAccepted</td><td>2026-11-09 16:51:26</td></tr>
      <tr><td>DeliveryPO</td><td>PO Kandy</td></tr>
      <tr><td>ReceivedDate</td><td>2026-11-11 14:32:37</td></tr>
      <tr><td>POSettled</td><td>PO Badulla</td></tr>
      <tr><td>SettledDate</td><td>2026-11-13 14:20:34</td></tr>
    </table>`;

    const res = parseCodDetailsHtml(html, "BD070817564LK");
    assert.ok(res);
    assert.equal(res.service, "cod");
    assert.equal(res.barcode, "BD070817564LK");
    assert.equal(res.statusCategory, "settled");
    assert.equal(res.acceptingOffice, "Badulla Post Office");
    assert.equal(res.acceptingOfficeQuery, "Badulla");
    assert.equal(res.deliveryOffice, "Kandy Post Office");
    assert.equal(res.deliveryOfficeQuery, "Kandy");
    assert.equal(res.settledDate, "2026-11-13 14:20:34");
    assert.equal(res.steps[3].label, "Settled");
    assert.equal(res.steps[3].state, "completed");
});

test("parseCodDetailsHtml and classifyCodStatus never mark PENDING DELIVERY or undelivered items as delivered", () => {
    const pendingDeliveryHtml = `
    <table class='result-table'>
      <tr><th>Field</th><th>Value</th></tr>
      <tr><td>Barcode</td><td>BD003579778LK</td></tr>
      <tr><td>Status</td><td>PENDING DELIVERY</td></tr>
      <tr><td>AcceptingPO</td><td>PO Kotagala</td></tr>
      <tr><td>DateAccepted</td><td>2026-11-19 10:12:00</td></tr>
      <tr><td>DeliveryPO</td><td>PO Kandy</td></tr>
      <tr><td>ReceivedDate</td><td>2026-11-20 04:14:00</td></tr>
    </table>`;

    const res = parseCodDetailsHtml(pendingDeliveryHtml, "BD003579778LK");
    assert.ok(res);
    assert.equal(res.statusLabel, "PENDING DELIVERY");
    assert.equal(res.statusCategory, "arrived");
    assert.equal(res.steps[0].state, "completed"); // Accepted
    assert.equal(res.steps[1].state, "completed"); // In Transit
    assert.equal(res.steps[2].state, "active");    // Arrived (awaiting delivery)
    assert.equal(res.steps[3].label, "Delivered");
    assert.equal(res.steps[3].state, "upcoming");  // NOT delivered yet!
    assert.ok(res.deliveryEstimate);

    // Exhaustive status string checks
    assert.equal(classifyCodStatus("PENDING DELIVERY", true), "arrived");
    assert.equal(classifyCodStatus("PENDING DELIVERY", false), "pending");
    assert.equal(classifyCodStatus("Awaiting Delivery", true), "arrived");
    assert.equal(classifyCodStatus("Ready for Delivery", true), "arrived");
    assert.equal(classifyCodStatus("Out for Delivery", true), "out_for_delivery");
    assert.equal(classifyCodStatus("Undelivered", true), "returned");
    assert.equal(classifyCodStatus("Not Delivered", true), "returned");
    assert.equal(classifyCodStatus("Delivery Failed", true), "returned");
    assert.equal(classifyCodStatus("Returned to Sender", true), "returned");
    assert.equal(classifyCodStatus("Delivered", true), "delivered");
    assert.equal(classifyCodStatus("Item Delivered", true), "delivered");
    assert.equal(classifyCodStatus("Settled", true), "settled");

    // Stale localStorage history self-healing
    const staleCached = {
        ...res,
        statusCategory: "delivered" as const,
        steps: res.steps.map((s) => ({ ...s, state: "completed" as const })),
    };
    const healed = normalizeCodTrackingResult(staleCached);
    assert.equal(healed.statusCategory, "arrived");
    assert.equal(healed.steps[2].state, "active");
    assert.equal(healed.steps[3].state, "upcoming");
});

test("parseSlpHtml parses 5-column SLP Courier tracking table", () => {
    const html = `
    <table>
      <tr><td>ID</td><td>Identification No:</td><td>Event</td><td>Data/Time</td><td>Location</td></tr>
      <tr><td>1</td><td>NA055922175LK</td><td>Receive item from customer</td><td>2026-11-14 13:09:59</td><td>Malambe (CO)</td></tr>
      <tr><td>2</td><td>NA055922175LK</td><td>Send Item To Delivery Office</td><td>2026-11-14 14:08:28</td><td>Malambe (CO)</td></tr>
      <tr><td>3</td><td>NA055922175LK</td><td>Receive item at delivery office</td><td>2026-11-16 03:36:26</td><td>Kandy (KY)</td></tr>
      <tr><td>4</td><td>NA055922175LK</td><td>Handed over to post man</td><td>2026-11-16 07:36:57</td><td>Kandy (KY)</td></tr>
      <tr><td>5</td><td>NA055922175LK</td><td>Item Delivered</td><td>2026-11-16 16:26:00</td><td>Kandy (KY)</td></tr>
    </table>`;

    const parsed = parseSlpHtml(html, "NA055922175LK");
    assert.equal(parsed.status, "ok");
    assert.ok(parsed.result);
    assert.equal(parsed.result.service, "slp");
    assert.equal(parsed.result.statusCategory, "delivered");
    assert.equal(parsed.result.statusLabel, "Delivered");
    assert.equal(parsed.result.events.length, 5);
    assert.equal(parsed.result.acceptingOffice, "Malambe (CO)");
    assert.equal(parsed.result.acceptingOfficeQuery, "Malambe");
    assert.equal(parsed.result.deliveryOffice, "Kandy (KY)");
    assert.equal(parsed.result.deliveryOfficeQuery, "Kandy");
    assert.equal(parsed.result.steps.length, 5);
    assert.equal(parsed.result.steps[4].state, "completed");
});

test("parseSlpHtml detects invalid CAPTCHA and no record found", () => {
    const invalidRes = parseSlpHtml("<body><div class='error'>Invalid Code</div></body>", "NA055922175LK");
    assert.equal(invalidRes.status, "invalid_captcha");

    const notFoundRes = parseSlpHtml("<body><p>No Record Found</p></body>", "NA055922175LK");
    assert.equal(notFoundRes.status, "not_found");
});

test("signUpstreamSessionCookie and verifyUpstreamSessionCookie round-trip and reject tampering", () => {
    const token = signUpstreamSessionCookie("PHPSESSID=e56iqdgimeleg5p4ahhe2rmj5c; path=/");
    assert.ok(token);
    assert.equal(verifyUpstreamSessionCookie(token), "PHPSESSID=e56iqdgimeleg5p4ahhe2rmj5c");
    assert.equal(verifyUpstreamSessionCookie(`${token}tampered`), null);
    assert.equal(signUpstreamSessionCookie("EVIL=12345"), null);
});

test("auto-detect handles arbitrary new domestic prefixes and getLiveAutoDetectSummary reflects routing", () => {
    // New domestic 2-letter prefixes auto-detect via parseBarcodes, detectTrackingQuery, and classifyBarcode
    assert.deepEqual(parseBarcodes("xz904218310lk, cq123456789lk"), ["XZ904218310LK", "CQ123456789LK"]);
    assert.deepEqual(detectTrackingQuery("XZ904218310LK"), ["XZ904218310LK"]);
    assert.equal(classifyBarcode("XZ904218310LK"), "cod_then_slp");
    assert.equal(getBarcodePrefixLabel("XZ904218310LK"), "COD / SLP Courier (Auto)");
    assert.equal(getBarcodePrefixLabel("RR123456789LK"), "Registered Post (Not tracked online)");

    const idle = getLiveAutoDetectSummary([], "");
    assert.equal(idle.pill, "AUTO");
    assert.equal(idle.tone, "idle");

    const typing = getLiveAutoDetectSummary([], "BD070");
    assert.equal(typing.pill, "AUTO");
    assert.match(typing.hint, /Keep typing/);

    const cod = getLiveAutoDetectSummary(["BD070817564LK"], "BD070817564LK");
    assert.equal(cod.pill, "COD");
    assert.equal(cod.tone, "cod");

    const slpNew = getLiveAutoDetectSummary(["XZ904218310LK"], "XZ904218310LK");
    assert.equal(slpNew.pill, "COD→SLP");
    assert.equal(slpNew.tone, "slp");
    assert.match(slpNew.hint, /^XZ detected/);

    const intl = getLiveAutoDetectSummary(["EE123456789GB"], "EE123456789GB");
    assert.equal(intl.pill, "UPU GB");
    assert.equal(intl.tone, "intl");

    const batch = getLiveAutoDetectSummary(["BD070817564LK", "BF009065544LK"], "BD070817564LK, BF009065544LK");
    assert.equal(batch.pill, "2 CODES");
    assert.equal(batch.tone, "batch");
});

test("classifyBarcode routes outbound Sri Lanka UPU prefixes (LA, LP, EE, CP, VV) to built-in UPU Global", () => {
    assert.equal(classifyBarcode("LA001271923LK"), "international");
    assert.equal(classifyBarcode("LP123456789LK"), "international");
    assert.equal(classifyBarcode("EE123456789LK"), "international");
    assert.equal(classifyBarcode("CP123456789LK"), "international");
    assert.equal(classifyBarcode("VV123456789LK"), "international");
    assert.equal(getBarcodePrefixLabel("LA001271923LK"), "Tracked Packet (UPU)");

    const outboundSummary = getLiveAutoDetectSummary(["LA001271923LK"], "LA001271923LK");
    assert.equal(outboundSummary.pill, "UPU LK");
    assert.equal(outboundSummary.tone, "intl");
    assert.match(outboundSummary.hint, /Global Track & Trace/);

    const laIntent = parseSmartSearchIntent("LA001271923lk");
    assert.ok(laIntent);
    assert.equal(laIntent.kind, "tracking");
    assert.equal(laIntent.primaryBarcode, "LA001271923LK");
    assert.equal(laIntent.classification, "international");
    assert.equal(laIntent.trackHref, "/track/LA001271923LK");
});

test("extractUpuFormState normalizes data URI whitespace and extracts ASP.NET fields", () => {
    const sampleB64 = Buffer.from("fake-jpeg-bytes-for-unit-test-1234567890abcdef").toString("base64");
    const html = `
    <form id="frmMain">
      <input type="hidden" name="__VIEWSTATE" value="/wEPDwUKLTUyNDE5ODE2MGRk" />
      <input type="hidden" name="__VIEWSTATEGENERATOR" value="0E00865D" />
      <input type="hidden" name="__EVENTVALIDATION" value="/wEdAAVtF9D/zTbJMlB0" />
      <div id="updatePanelMain">
        <img src="data:image/jpeg;base64, ${sampleB64}" id="imgCaptcha" />
        <input name="txtCaptchaEncCode" type="text" value="aaY2v+vYYWlmRXKq/jPIOL3y9IeEgNTmQQqMO/0YuiM=" />
      </div>
    </form>`;

    const extracted = extractUpuFormState(html);
    assert.ok(extracted);
    assert.equal(extracted.captchaImage, `data:image/jpeg;base64,${sampleB64}`);
    assert.equal(extracted.viewState, "/wEPDwUKLTUyNDE5ODE2MGRk");
    assert.equal(extracted.viewStateGenerator, "0E00865D");
    assert.equal(extracted.eventValidation, "/wEdAAVtF9D/zTbJMlB0");
    assert.equal(extracted.captchaEncCode, "aaY2v+vYYWlmRXKq/jPIOL3y9IeEgNTmQQqMO/0YuiM=");
});

test("parseUpuHtml parses live LA001271923LK Item summary, Activity summary, and partial destination warning", () => {
    const sampleB64 = Buffer.from("next-captcha-jpeg-bytes-for-unit-test-1234567890").toString("base64");
    const html = `
    <form id="frmMain">
      <input type="hidden" name="__VIEWSTATE" value="/wEPDwUKMTIzNDU2" />
      <input type="hidden" name="__VIEWSTATEGENERATOR" value="0E00865D" />
      <input type="hidden" name="__EVENTVALIDATION" value="/wEdAAVtF9D/next" />
      <div id="updatePanelMain">
        <div>
          <img src="data:image/jpeg;base64, ${sampleB64}" id="imgCaptcha" />
          <input name="txtCaptchaCode" type="text" id="txtCaptchaCode" />
          <span id="rqCaptchaCode" style="color:Red;visibility:hidden;">*</span>
          <input name="txtCaptchaEncCode" type="text" value="NextEncToken==" />
          <input name="txtItemID" type="text" value="LA001271923LK" />
        </div>
        <h3>Item summary</h3>
        <table>
          <tr><th>Tracking number</th><th>Origin</th><th>Destination</th><th>Status</th></tr>
          <tr><td>LA001271923LK</td><td>SRI LANKA</td><td>UNITED KINGDOM</td><td>On route</td></tr>
        </table>
        <h3>Activity summary</h3>
        <table>
          <tr><th>Local date/time</th><th>Activity</th><th>Location</th><th>Remarks</th></tr>
          <tr><td>12/10/2026 12:53 PM</td><td>Posting/Collection</td><td>KDP20001</td><td></td></tr>
          <tr><td>12/10/2026 4:27 PM</td><td>Posting/Collection</td><td>KDP20001</td><td></td></tr>
          <tr><td>12/11/2026 10:41 AM</td><td>Departure from outward office of exchange</td><td>COLOMBO</td><td></td></tr>
        </table>
        <span class="warning">No tracking information is available from UNITED KINGDOM</span>
      </div>
    </form>`;

    const parsed = parseUpuHtml(html, "LA001271923LK");
    assert.equal(parsed.status, "ok");
    assert.ok(parsed.result);
    assert.ok(parsed.nextFormState);
    assert.equal(parsed.result.service, "upu");
    assert.equal(parsed.result.barcode, "LA001271923LK");
    assert.equal(parsed.result.originCountry, "Sri Lanka");
    assert.equal(parsed.result.destinationCountry, "United Kingdom");
    assert.equal(parsed.result.statusLabel, "On route");
    assert.equal(parsed.result.statusCategory, "in_transit");
    assert.equal(parsed.result.events.length, 3);
    assert.equal(parsed.result.events[0].location, "KDP20001");
    assert.equal(parsed.result.events[0].officeQuery, "20001");
    assert.equal(parsed.result.events[2].location, "COLOMBO");
    assert.equal(parsed.result.events[2].officeQuery, "Colombo");
    assert.deepEqual(parsed.result.notices, [
        "No tracking information is available from UNITED KINGDOM",
    ]);
    assert.equal(parsed.result.steps[0].state, "completed"); // Posted
    assert.equal(parsed.result.steps[1].state, "active");    // Exported
    assert.equal(parsed.result.steps[2].state, "upcoming");  // Destination

    const fmt = formatTrackingTimestamp("12/10/2026 12:53 PM");
    assert.ok(fmt);
    assert.equal(fmt.dateShort, "10 Dec 2026");
    assert.equal(fmt.timeShort, "12:53 PM");
    assert.equal(fmt.postmarkDate, "10 DEC 26");
});

test("parseUpuHtml detects invalid CAPTCHA, not found, delivered, and unsuccessful delivery attempts", () => {
    const sampleB64 = Buffer.from("invalid-retry-jpeg-bytes-for-unit-test-1234567890").toString("base64");
    const invalidHtml = `
    <form id="frmMain">
      <input type="hidden" name="__VIEWSTATE" value="/wEPDwUKInvalid" />
      <input type="hidden" name="__VIEWSTATEGENERATOR" value="0E00865D" />
      <input type="hidden" name="__EVENTVALIDATION" value="/wEdAAVtF9D/invalid" />
      <div id="updatePanelMain">
        <img src="data:image/jpeg;base64, ${sampleB64}" id="imgCaptcha" />
        <span id="lblCaptchaInvalid" style="color:Red;">Invalid captcha</span>
        <input name="txtCaptchaEncCode" type="text" value="RetryEnc==" />
      </div>
    </form>`;
    const invalid = parseUpuHtml(invalidHtml, "LA001271923LK");
    assert.equal(invalid.status, "invalid_captcha");
    assert.ok(invalid.nextFormState);

    const notFoundHtml = `
    <div id="updatePanelMain">
      <span class="warning">No tracking information is available for this item</span>
    </div>`;
    const notFound = parseUpuHtml(notFoundHtml, "XX000000000US");
    assert.equal(notFound.status, "not_found");
    assert.equal(notFound.warningMessage, "No tracking information is available for this item");

    const attemptHtml = `
    <div id="updatePanelMain">
      <table>
        <tr><th>Tracking number</th><th>Origin</th><th>Destination</th><th>Status</th></tr>
        <tr><td>EE123456789GB</td><td>UNITED KINGDOM</td><td>SRI LANKA</td><td>Attempted delivery</td></tr>
      </table>
      <table>
        <tr><th>Local date/time</th><th>Activity</th><th>Location</th><th>Remarks</th></tr>
        <tr><td>12/11/2026 2:10 PM</td><td>Unsuccessful item delivery attempt</td><td>COLOMBO</td><td>Addressee absent</td></tr>
        <tr><td>12/09/2026 9:00 AM</td><td>Posting/Collection</td><td>LONDON</td><td></td></tr>
      </table>
    </div>`;
    const attempt = parseUpuHtml(attemptHtml, "EE123456789GB");
    assert.equal(attempt.status, "ok");
    assert.ok(attempt.result);
    assert.equal(attempt.result.statusCategory, "out_for_delivery");
    // Reverse-chronological rows normalized to chronological order
    assert.equal(attempt.result.events[0].activity, "Posting/Collection");
    assert.equal(attempt.result.events[1].activity, "Unsuccessful item delivery attempt");
    assert.equal(attempt.result.events[1].remarks, "Addressee absent");
    assert.equal(attempt.result.steps[4].state, "upcoming");

    const deliveredHtml = `
    <div id="updatePanelMain">
      <table>
        <tr><th>Tracking number</th><th>Origin</th><th>Destination</th><th>Status</th></tr>
        <tr><td>EE123456789GB</td><td>UNITED KINGDOM</td><td>SRI LANKA</td><td>Delivered</td></tr>
      </table>
      <table>
        <tr><th>Local date/time</th><th>Activity</th><th>Location</th><th>Remarks</th></tr>
        <tr><td>12/09/2026 9:00 AM</td><td>Posting/Collection</td><td>LONDON</td><td></td></tr>
        <tr><td>12/11/2026 3:30 PM</td><td>Final delivery</td><td>KANDY</td><td>Signed by recipient</td></tr>
      </table>
    </div>`;
    const delivered = parseUpuHtml(deliveredHtml, "EE123456789GB");
    assert.equal(delivered.status, "ok");
    assert.ok(delivered.result);
    assert.equal(delivered.result.statusCategory, "delivered");
    assert.equal(delivered.result.steps[4].state, "completed");
});

test("signUpuFormSession and consumeUpuFormSession round-trip, reject tampering, and enforce single-use", async () => {
    const token = signUpuFormSession({
        viewState: "/wEPDwUKLTUyNDE5ODE2MGRk",
        viewStateGenerator: "0E00865D",
        eventValidation: "/wEdAAVtF9D/zTbJMlB0",
        captchaEncCode: "aaY2v+vYYWlmRXKq/jPIOL3y9IeEgNTmQQqMO/0YuiM=",
    });
    assert.ok(token);
    assert.equal(verifyUpuFormSession(`${token}tampered`), null);

    const first = await consumeUpuFormSession(token!);
    assert.ok(first);
    assert.equal(first.viewStateGenerator, "0E00865D");
    assert.equal(first.captchaEncCode, "aaY2v+vYYWlmRXKq/jPIOL3y9IeEgNTmQQqMO/0YuiM=");

    // Single-use replay rejection
    const replay = await consumeUpuFormSession(token!);
    assert.equal(replay, null);
});

test("Sri Lanka Local IPS codes (^[A-Z]{2,4}\\d{5}$) resolve via 5-digit postcode & zone fallback without false foreign matches", () => {
    assert.equal(extractSriLankaLocalIpsPostalCode("KDP20001"), "20001");
    assert.equal(extractSriLankaLocalIpsPostalCode("KTG20800"), "20800");
    assert.equal(extractSriLankaLocalIpsPostalCode("CMP00101"), "00101");
    assert.equal(extractSriLankaLocalIpsPostalCode("GBR99999"), null); // 99 is not a Sri Lanka postal zone
    assert.equal(extractSriLankaLocalIpsPostalCode("COLOMBO"), null);

    // Offline/pre-index fallback links cleanly to district name instead of dead synthetic code
    const preIndex = resolveTrackingOffice("KDP20001", "20001", null);
    assert.equal(preIndex.href, "/browse?q=Kandy");

    const engine = new LocalOfficeSearchEngine(
        encodeOfficeIndex(officesData as Parameters<typeof encodeOfficeIndex>[0])
    );

    // Synthetic branch code (20001 -> controlling office Kandy 20000)
    const kdp = resolveTrackingOffice("KDP20001", "20001", engine);
    assert.equal(kdp.slug, "kandy-20000");
    assert.equal(kdp.postalCode, "20000");
    assert.equal(kdp.href, "/office/kandy-20000");

    // Exact postcode match inside Local IPS code (20800 -> Katugastota)
    const ktg = resolveTrackingOffice("KTG20800", "20800", engine);
    assert.equal(ktg.slug, "katugastota-20800");
    assert.equal(ktg.postalCode, "20800");

    // Synthetic branch code under Negombo (11501 -> 11500)
    const ngp = resolveTrackingOffice("NGP11501", "11501", engine);
    assert.equal(ngp.slug, "negombo-11500");
    assert.equal(ngp.postalCode, "11500");

    // Synthetic Colombo branch code (00101 -> 00100 Colombo G. P. O.)
    const cmp = resolveTrackingOffice("CMP00101", "00101", engine);
    assert.equal(cmp.postalCode, "00100");
    assert.match(cmp.href, /^\/office\/colombo/);

    // Foreign facility code matching [A-Z]{3}\d{5} on non-Sri-Lanka leg must NOT resolve as Sri Lanka office
    const foreignHtml = `
    <div id="updatePanelMain">
      <table>
        <tr><th>Tracking number</th><th>Origin</th><th>Destination</th><th>Status</th></tr>
        <tr><td>LE142565858US</td><td>UNITED STATES</td><td>UNITED KINGDOM</td><td>On route</td></tr>
      </table>
      <table>
        <tr><th>Local date/time</th><th>Activity</th><th>Location</th><th>Remarks</th></tr>
        <tr><td>12/10/2026 9:00 AM</td><td>Posting/Collection</td><td>JFK11430</td><td></td></tr>
      </table>
    </div>`;
    const foreignParsed = parseUpuHtml(foreignHtml, "LE142565858US");
    assert.equal(foreignParsed.status, "ok");
    assert.equal(foreignParsed.result?.events[0].officeQuery, undefined);
});
