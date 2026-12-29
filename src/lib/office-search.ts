/**
 * Unified Sri Lanka Post office search engine core:
 * - Sri Lankan Romanization phonetic normalization (v/w, th/t, dh/d, ch/c, sh/s, ee/i, oo/u, y/i, geminates, vowel/nasal drift)
 * - Sinhala/Tamil script + Romanized + Colombo 01–15 alias resolution
 * - Multi-word & parenthetical alias tokenization ("Seethawaka (Awissawella)", "Colombo G. P. O.", "Kottawa Galle")
 * - Zero-allocation bounded Damerau-Levenshtein typo tolerance (insertions, deletions, substitutions, transpositions)
 * - Principled multi-tier ranking (Main PO tie-breakers; division matches never hijack name matches)
 * - Smart "Did you mean / Also matches" hint detection
 * - SQL/Postgres query variant generator for server-side fallback consistency
 */

import {
    HAS_INDIC_SCRIPT_REGEX,
    resolveAlias,
    resolveRomanizedAlias,
    type RomanizedPlaceAlias,
} from "./place-aliases";
import { normalizePostalCode, postalCodeSearchVariants } from "./site";

export type SearchMatchKind =
    | "exact"
    | "code"
    | "alias"
    | "prefix"
    | "phonetic"
    | "contains"
    | "fuzzy"
    | "division";

export interface SearchSuggestionHint {
    /** Canonical office name suggested for the user's query (e.g. "Welamboda", "Welimada", "Kalutara") */
    term: string;
    postalCode?: string;
    slug?: string;
    /** "did_you_mean" when query didn't literally match; "also_matches" when a phonetic twin also exists */
    kind: "did_you_mean" | "also_matches";
}

export interface SearchableOfficeInput {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    shortCode?: string;
    division?: string;
    type?: string;
    grade?: string;
}

export interface SearchableOfficeMeta {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    division: string;
    nameLower: string;
    nameCompact: string;
    phoneticStrict: string;
    phoneticLoose: string;
    /** Normalized word tokens (with joined initials like "g. p. o." -> "gpo") */
    tokens: string[];
    tokensStrict: string[];
    tokensLoose: string[];
    /** Parenthetical aliases extracted from names like "Seethawaka (Awissawella)" -> ["awissawella"] */
    parenStrict: string[];
    parenLoose: string[];
    codeLower: string;
    codeStripped: string;
    shortCodeLower: string;
    divisionLower: string;
    divisionCompact: string;
    divisionStrict: string;
    divisionLoose: string;
    /** Lower is better: 0 = primary main/supra PO with postcode, 1 = specialized main PO, 2 = SPO with code, 3 = other */
    officePriority: number;
}

export interface PreparedOfficeQuery {
    rawInput: string;
    cleanedTerm: string;
    qLower: string;
    qCompact: string;
    qStrict: string;
    qLoose: string;
    qTokens: string[];
    qTokensStrict: string[];
    qTokensLoose: string[];
    isNumeric: boolean;
    codeVariants: string[];
    /** Resolved from Sinhala/Tamil script alias */
    scriptAliasTarget: string | null;
    /** Resolved from Romanized/colloquial/Colombo 01–15 alias */
    romanAlias: RomanizedPlaceAlias | null;
    aliasCompact: string;
    aliasStrict: string;
    aliasLoose: string;
    aliasPostalCode: string;
}

export interface OfficeMatchScore {
    score: number;
    matchKind: SearchMatchKind;
    isCorrection: boolean;
}

const SUB_QUALIFIER_RE =
    /\b(bazaar|bazzar|bazar|hospital|secretariat|courts?|branch|bus\s*stand|camp|university|rmsc|market|complex|administrative|council|station|estate|junction|jn|school|college|temple|town|sacred\s*city|rural|kachcheri|museum|factory|labour|corporation|fort|airport|air\s*port|i\s*p\s*z|ipz)\b/i;

/**
 * Strict Sri Lankan Romanization phonetic key.
 * Unifies exact Sinhala/Tamil transliteration equivalents while keeping distinct vowels intact:
 * - v <-> w ("velamboda" == "welamboda", "velimada" == "welimada", "vattala" == "wattala")
 * - th/t, dh/d, bh/b, gh/g, kh/k, sh/s, zh/l, ph/f, ck/q/hard-c -> k, ch -> c
 * - long vowels (aa->a, ae->e, oo->u, internal ee->i, trailing ee->e, y->i)
 * - double/geminate consonants collapsed ("bataramulla" == "battaramulla", "jafna" == "jaffna")
 */
export function toSriLankanPhonetic(raw: string): string {
    const compact = raw.toLowerCase().replace(/[^a-z0-9]/g, "");
    if (!compact) return "";
    return compact
        .replace(/ck/g, "k")
        .replace(/q/g, "k")
        .replace(/ch/g, "\u0001")
        .replace(/c(?=[eiy])/g, "s")
        .replace(/c/g, "k")
        .replace(/\u0001/g, "c")
        .replace(/v/g, "w")
        .replace(/th/g, "t")
        .replace(/dh/g, "d")
        .replace(/bh/g, "b")
        .replace(/gh/g, "g")
        .replace(/kh/g, "k")
        .replace(/sh/g, "s")
        .replace(/zh/g, "l")
        .replace(/ph/g, "f")
        .replace(/ee$/g, "e")
        .replace(/ee/g, "i")
        .replace(/oo/g, "u")
        .replace(/aa/g, "a")
        .replace(/ae/g, "e")
        .replace(/y/g, "i")
        .replace(/(.)\1+/g, "$1");
}

/**
 * Loose Sri Lankan phonetic key built on top of `toSriLankanPhonetic`.
 * Captures common Sinhala/Tamil unstressed vowel drift (a <-> e), f <-> p, and
 * prenasalized stop omissions (mb/b, nd/d, ng/g):
 * - "dehiwela" == "dehiwala"
 * - "wellawatta" == "wellawatte" == "wallawatta"
 * - "tangalla" == "tangalle"
 * - "kegala" == "kegalle"
 * - "kurunagala" == "kurunegala"
 * - "malabe" == "malambe"
 * - "kiribathkumbura" == "kiribathkubura"
 * - "heerassagala" == "heeressagala"
 */
export function toSriLankanPhoneticLoose(strictKey: string): string {
    if (!strictKey) return "";
    return strictKey
        .replace(/e/g, "a")
        .replace(/f/g, "p")
        .replace(/mb/g, "b")
        .replace(/nd/g, "d")
        .replace(/ng/g, "g")
        .replace(/(.)\1+/g, "$1");
}

/**
 * Joins spaced single-letter abbreviations ("G. P. O." -> "gpo", "I P Z" -> "ipz")
 * before splitting into normalized alphanumeric tokens.
 */
export function extractSearchTokens(raw: string): string[] {
    if (!raw) return [];
    const normalized = raw
        .toLowerCase()
        // Collapse dotted/spaced single-letter initialisms like "g. p. o." or "i p z"
        .replace(/\b([a-z])(?:\.?\s+(?=[a-z](?:\.|\b)))+/g, (match) =>
            match.replace(/[\s.]+/g, "")
        )
        .replace(/[^a-z0-9]+/g, " ")
        .trim();

    if (!normalized) return [];
    return normalized.split(" ").filter(Boolean);
}

function extractParentheticalAliases(raw: string): string[] {
    const out: string[] = [];
    const re = /\(([^)]+)\)/g;
    let m: RegExpExecArray | null;
    while ((m = re.exec(raw)) !== null) {
        const inner = m[1].trim();
        if (inner.length >= 3) {
            out.push(inner);
        }
    }
    return out;
}

/**
 * Strips generic postal noise words ("post office", "main", "branch", "sub", and
 * non-Colombo "gpo") while preserving the core place name.
 */
export function cleanOfficeSearchTerm(raw: string): string {
    const trimmed = raw.trim();
    if (!trimmed) return "";

    let stripped = trimmed
        .replace(/\b(sub\s+post\s+office|post\s*office|main|branch|sub)\b/gi, " ")
        .replace(/\s+/g, " ")
        .trim();

    // Strip trailing "gpo" / "g.p.o." when paired with another town (e.g. "kandy gpo" -> "kandy"),
    // but keep "colombo gpo" / "gpo" intact so Colombo G. P. O. matches directly.
    if (/\bg\.?\s*p\.?\s*o\.?\b/i.test(stripped) && !/\bcolombo\b/i.test(stripped)) {
        const withoutGpo = stripped
            .replace(/\bg\.?\s*p\.?\s*o\.?\b/gi, " ")
            .replace(/\s+/g, " ")
            .trim();
        if (withoutGpo.length >= 2) {
            stripped = withoutGpo;
        }
    }

    return stripped || trimmed;
}

// Reusable Int32Array buffers for zero-allocation bounded Damerau-Levenshtein
const MAX_DL_LEN = 128;
let dlPrev2 = new Int32Array(MAX_DL_LEN + 1);
let dlPrev1 = new Int32Array(MAX_DL_LEN + 1);
let dlCurr = new Int32Array(MAX_DL_LEN + 1);

/**
 * Bounded Damerau-Levenshtein edit distance (supports adjacent transpositions at cost 1,
 * e.g. "knady" <-> "kandy", "welabmoda" <-> "welamboda").
 * Returns `maxDist + 1` as soon as the minimum possible distance exceeds `maxDist`.
 */
export function boundedDamerauLevenshtein(a: string, b: string, maxDist: number): number {
    if (a === b) return 0;
    const lenA = a.length;
    const lenB = b.length;
    if (Math.abs(lenA - lenB) > maxDist) return maxDist + 1;
    if (lenA === 0) return lenB <= maxDist ? lenB : maxDist + 1;
    if (lenB === 0) return lenA <= maxDist ? lenA : maxDist + 1;

    if (lenB > MAX_DL_LEN) {
        // Fallback for abnormally long strings
        dlPrev2 = new Int32Array(lenB + 1);
        dlPrev1 = new Int32Array(lenB + 1);
        dlCurr = new Int32Array(lenB + 1);
    }

    for (let j = 0; j <= lenB; j++) {
        dlPrev1[j] = j;
    }

    for (let i = 1; i <= lenA; i++) {
        dlCurr[0] = i;
        let rowMin = i;
        const chA = a.charCodeAt(i - 1);
        const prevChA = i > 1 ? a.charCodeAt(i - 2) : -1;

        for (let j = 1; j <= lenB; j++) {
            const chB = b.charCodeAt(j - 1);
            const cost = chA === chB ? 0 : 1;

            let val = dlPrev1[j] + 1; // deletion
            const ins = dlCurr[j - 1] + 1; // insertion
            if (ins < val) val = ins;
            const sub = dlPrev1[j - 1] + cost; // substitution
            if (sub < val) val = sub;

            if (i > 1 && j > 1 && chA === b.charCodeAt(j - 2) && prevChA === chB) {
                const trans = dlPrev2[j - 2] + 1;
                if (trans < val) val = trans;
            }

            dlCurr[j] = val;
            if (val < rowMin) rowMin = val;
        }

        if (rowMin > maxDist) return maxDist + 1;

        // Rotate buffers without allocation
        const tmp = dlPrev2;
        dlPrev2 = dlPrev1;
        dlPrev1 = dlCurr;
        dlCurr = tmp;
    }

    return dlPrev1[lenB];
}

/**
 * Checks bounded Damerau-Levenshtein distance between `query` and the best prefix of `target`.
 * Unlike naive `target.slice(0, query.length + maxDist)`, checks lengths `qLen - 1`, `qLen`,
 * and `qLen + 1` so prefix typos like "colobo" vs "colombogpo" or "velam" vs "welamboda"
 * never incur false extra-character penalties!
 */
function bestPrefixEditDistance(query: string, target: string, maxDist: number): number {
    const qLen = query.length;
    const tLen = target.length;
    if (tLen === 0) return maxDist + 1;

    let best = maxDist + 1;
    const minSlice = Math.max(1, qLen - maxDist);
    const maxSlice = Math.min(tLen, qLen + maxDist);

    // Check exact query length first (fastest hit for substitutions/transpositions)
    if (qLen <= tLen) {
        const dSame = boundedDamerauLevenshtein(query, target.slice(0, qLen), maxDist);
        if (dSame < best) best = dSame;
        if (best <= 1) return best;
    }

    for (let sliceLen = minSlice; sliceLen <= maxSlice; sliceLen++) {
        if (sliceLen === qLen) continue;
        const d = boundedDamerauLevenshtein(query, target.slice(0, sliceLen), Math.min(maxDist, best - 1));
        if (d < best) best = d;
        if (best === 0) return 0;
    }

    return best;
}

function computeOfficePriority(input: SearchableOfficeInput, normalizedCode: string): number {
    const typeLow = (input.type || "Post Office").toLowerCase();
    const isSupra = /supra/i.test(input.grade || "") || typeLow === "supra post office";
    const isGpo = typeLow === "general post office";
    const isMainType = isSupra || isGpo || typeLow === "post office" || typeLow === "";
    const hasCode = /^\d{5}$/.test(normalizedCode);
    const hasQualifier = SUB_QUALIFIER_RE.test(input.name);

    if ((isSupra || isGpo) && hasCode && !hasQualifier) return 0;
    if (isMainType && hasCode && !hasQualifier) return 0;
    if (isMainType && hasCode) return 1;
    if (hasCode && typeLow !== "agency post office") return 2;
    return 3;
}

/**
 * Precomputes all lowercase, compact, phonetic, and token fields for one post office.
 */
export function buildSearchableOfficeMeta(input: SearchableOfficeInput): SearchableOfficeMeta {
    const normalizedCode = normalizePostalCode(input.postalCode);
    const nameTrimmed = input.name.trim();
    const nameLower = nameTrimmed.toLowerCase();
    const tokens = extractSearchTokens(nameTrimmed);
    const nameCompact = tokens.join("");
    const phoneticStrict = toSriLankanPhonetic(nameCompact);
    const phoneticLoose = toSriLankanPhoneticLoose(phoneticStrict);

    const tokensStrict = tokens.map(toSriLankanPhonetic).filter(Boolean);
    const tokensLoose = tokensStrict.map(toSriLankanPhoneticLoose).filter(Boolean);

    const parens = extractParentheticalAliases(nameTrimmed);
    const parenStrict = parens.map(toSriLankanPhonetic).filter(Boolean);
    const parenLoose = parenStrict.map(toSriLankanPhoneticLoose).filter(Boolean);

    const division = (input.division || "").trim();
    const divisionLower = division.toLowerCase();
    const divisionCompact = divisionLower.replace(/[^a-z0-9]/g, "");
    const divisionStrict = toSriLankanPhonetic(divisionCompact);
    const divisionLoose = toSriLankanPhoneticLoose(divisionStrict);

    const codeLower = normalizedCode.toLowerCase();

    return {
        id: input.id,
        slug: input.slug,
        name: nameTrimmed,
        postalCode: normalizedCode,
        division,
        nameLower,
        nameCompact,
        phoneticStrict,
        phoneticLoose,
        tokens,
        tokensStrict,
        tokensLoose,
        parenStrict,
        parenLoose,
        codeLower,
        codeStripped: codeLower.replace(/^0+/, ""),
        shortCodeLower: (input.shortCode || "").trim().toLowerCase(),
        divisionLower,
        divisionCompact,
        divisionStrict,
        divisionLoose,
        officePriority: computeOfficePriority(input, normalizedCode),
    };
}

/**
 * Parses and normalizes a raw user query once before scanning offices.
 */
export function prepareOfficeQuery(rawInput: string): PreparedOfficeQuery {
    const trimmed = rawInput.trim();
    const scriptAliasTarget =
        trimmed && HAS_INDIC_SCRIPT_REGEX.test(trimmed) ? resolveAlias(trimmed) : null;

    const effectiveRaw = scriptAliasTarget ?? trimmed;
    const romanAlias = resolveRomanizedAlias(effectiveRaw) ?? resolveRomanizedAlias(cleanOfficeSearchTerm(effectiveRaw));

    const cleanedTerm = cleanOfficeSearchTerm(effectiveRaw);
    const qLower = cleanedTerm.toLowerCase();
    const qTokens = extractSearchTokens(cleanedTerm);
    const qCompact = qTokens.join("");
    const qStrict = toSriLankanPhonetic(qCompact);
    const qLoose = toSriLankanPhoneticLoose(qStrict);
    const qTokensStrict = qTokens.map(toSriLankanPhonetic).filter(Boolean);
    const qTokensLoose = qTokensStrict.map(toSriLankanPhoneticLoose).filter(Boolean);
    const isNumeric = /^\d+$/.test(cleanedTerm);
    const codeVariants = postalCodeSearchVariants(cleanedTerm).map((v) => v.toLowerCase());

    const aliasTarget = romanAlias?.target ?? "";
    const aliasCompact = aliasTarget ? extractSearchTokens(aliasTarget).join("") : "";
    const aliasStrict = aliasCompact ? toSriLankanPhonetic(aliasCompact) : "";
    const aliasLoose = aliasStrict ? toSriLankanPhoneticLoose(aliasStrict) : "";
    const aliasPostalCode = romanAlias?.postalCode ? normalizePostalCode(romanAlias.postalCode) : "";

    return {
        rawInput: trimmed,
        cleanedTerm,
        qLower,
        qCompact,
        qStrict,
        qLoose,
        qTokens,
        qTokensStrict,
        qTokensLoose,
        isNumeric,
        codeVariants,
        scriptAliasTarget,
        romanAlias,
        aliasCompact,
        aliasStrict,
        aliasLoose,
        aliasPostalCode,
    };
}

function scoreMultiTokenMatch(meta: SearchableOfficeMeta, pq: PreparedOfficeQuery): OfficeMatchScore | null {
    if (pq.qTokens.length < 2) return null;

    let allMatched = true;
    let matchedNameTokens = 0;
    let usedPhoneticOrFuzzy = false;

    for (let i = 0; i < pq.qTokens.length; i++) {
        const qt = pq.qTokens[i];
        const qtStrict = pq.qTokensStrict[i] || qt;
        const qtLoose = pq.qTokensLoose[i] || qtStrict;

        const nameLiteralHit = meta.tokens.some((t) => t === qt || t.startsWith(qt));
        if (nameLiteralHit) {
            matchedNameTokens++;
            continue;
        }

        const namePhoneticHit =
            qtStrict.length >= 2 &&
            meta.tokensStrict.some((t) => t === qtStrict || t.startsWith(qtStrict));
        if (namePhoneticHit) {
            matchedNameTokens++;
            usedPhoneticOrFuzzy = true;
            continue;
        }

        const nameLooseHit =
            qtLoose.length >= 4 &&
            meta.tokensLoose.some((t) => t === qtLoose || (qtLoose.length >= 5 && t.startsWith(qtLoose)));
        if (nameLooseHit) {
            matchedNameTokens++;
            usedPhoneticOrFuzzy = true;
            continue;
        }

        const divLiteralHit =
            meta.divisionLower.includes(qt) ||
            (qtStrict.length >= 3 && meta.divisionStrict.includes(qtStrict));
        if (divLiteralHit) {
            continue;
        }

        // Fuzzy token fallback for >= 4 char words (e.g. "nuvara eliya" or "gale fort")
        if (qtStrict.length >= 4) {
            const maxD = qtStrict.length >= 7 ? 2 : 1;
            const fuzzyHit = meta.tokensStrict.some(
                (t) =>
                    Math.abs(t.length - qtStrict.length) <= maxD &&
                    boundedDamerauLevenshtein(qtStrict, t, maxD) <= maxD
            );
            if (fuzzyHit) {
                matchedNameTokens++;
                usedPhoneticOrFuzzy = true;
                continue;
            }
        }

        allMatched = false;
        break;
    }

    if (!allMatched || matchedNameTokens === 0) return null;

    if (matchedNameTokens === pq.qTokens.length) {
        return {
            score: usedPhoneticOrFuzzy ? 700 : 760,
            matchKind: usedPhoneticOrFuzzy ? "phonetic" : "prefix",
            isCorrection: usedPhoneticOrFuzzy,
        };
    }

    // e.g. "kottawa galle" or "kandy south" (name + division token match)
    return {
        score: usedPhoneticOrFuzzy ? 660 : 730,
        matchKind: usedPhoneticOrFuzzy ? "phonetic" : "contains",
        isCorrection: usedPhoneticOrFuzzy,
    };
}

/**
 * Scores a single office against a prepared query. Returns `null` if the office does not match.
 *
 * Score bands (higher = better):
 * - 1000: Exact name, compact name, postal code, or short code match
 * - 930:  Exact alias match (Sinhala/Tamil script, Romanized Sinhala/Tamil, Colombo 01–15)
 * - 880:  Exact strict Sri Lankan phonetic match (e.g. "velamboda" -> "Welamboda", "kaluthara" -> "Kalutara")
 * - 830:  Exact loose Sri Lankan phonetic match (e.g. "dehiwela" -> "Dehiwala", "kegala" -> "Kegalle")
 * - 770:  Literal prefix / postcode prefix / short code prefix / exact token match
 * - 720:  Strict phonetic prefix or phonetic token match (e.g. "velam" -> "Welamboda", "velisara" -> "Mahabage-Welisara")
 * - 650:  Loose phonetic prefix match (e.g. "wellaw" -> "Wallawatta", "malab" -> "Malambe")
 * - 590:  Literal substring / compact substring / postcode contains
 * - 400–545: Damerau-Levenshtein fuzzy match (ranked tightly by edit distance & length proximity)
 * - 300–350: Division match (always below name matches so "Kaluthara" puts "Kalutara (12000)" #1)
 */
export function scoreOfficeMatch(
    meta: SearchableOfficeMeta,
    pq: PreparedOfficeQuery,
    mode: "name" | "division" | "all" = "name"
): OfficeMatchScore | null {
    const { qLower, qCompact, qStrict, qLoose, codeVariants, isNumeric } = pq;
    if (!qLower) return null;

    if (mode === "division") {
        if (!meta.divisionLower) return null;
        if (meta.divisionLower === qLower || (qCompact && meta.divisionCompact === qCompact)) {
            return { score: 1000, matchKind: "exact", isCorrection: false };
        }
        if (qStrict.length >= 3 && meta.divisionStrict === qStrict) {
            return { score: 900, matchKind: "phonetic", isCorrection: meta.divisionLower !== qLower };
        }
        if (
            meta.divisionLower.startsWith(qLower) ||
            (qCompact.length >= 2 && meta.divisionCompact.startsWith(qCompact))
        ) {
            return { score: 800, matchKind: "prefix", isCorrection: false };
        }
        if (qStrict.length >= 3 && meta.divisionStrict.startsWith(qStrict)) {
            return { score: 720, matchKind: "phonetic", isCorrection: true };
        }
        if (
            meta.divisionLower.includes(qLower) ||
            (qCompact.length >= 3 && meta.divisionCompact.includes(qCompact))
        ) {
            return { score: 600, matchKind: "contains", isCorrection: false };
        }
        if (qLoose.length >= 4 && (meta.divisionLoose === qLoose || meta.divisionLoose.startsWith(qLoose))) {
            return { score: 560, matchKind: "phonetic", isCorrection: true };
        }
        if (!isNumeric && qStrict.length >= 4) {
            const maxDist = qStrict.length >= 7 ? 2 : 1;
            const d = bestPrefixEditDistance(qStrict, meta.divisionStrict, maxDist);
            if (d <= maxDist) {
                return { score: 480 - d * 50, matchKind: "fuzzy", isCorrection: true };
            }
        }
        return null;
    }

    // --- 1. Postal code & Short code exact/prefix checks ---
    const isCodeExact =
        meta.codeLower !== "" &&
        (meta.codeLower === qLower ||
            (codeVariants.length > 0 &&
                (codeVariants.includes(meta.codeLower) ||
                    (meta.codeStripped !== "" && codeVariants.includes(meta.codeStripped)))));
    const isShortExact = meta.shortCodeLower !== "" && meta.shortCodeLower === qLower;

    if (isCodeExact || isShortExact) {
        return { score: 1000, matchKind: "code", isCorrection: false };
    }

    // --- 2. Literal exact name / compact name match ---
    const isLiteralExact =
        meta.nameLower === qLower || (qCompact.length >= 2 && meta.nameCompact === qCompact);
    if (isLiteralExact) {
        return {
            score: 1000,
            matchKind: pq.scriptAliasTarget ? "alias" : "exact",
            isCorrection: false,
        };
    }

    // --- 3. Romanized / Colloquial / Colombo 01–15 alias match ---
    if (pq.romanAlias) {
        const aliasCodeHit = Boolean(pq.aliasPostalCode && meta.codeLower === pq.aliasPostalCode);
        const aliasNameHit = Boolean(
            pq.aliasCompact &&
                (meta.nameCompact === pq.aliasCompact ||
                    (pq.aliasStrict && meta.phoneticStrict === pq.aliasStrict))
        );
        if (aliasCodeHit && aliasNameHit) {
            return { score: 960, matchKind: "alias", isCorrection: true };
        }
        if (aliasNameHit) {
            return { score: 940, matchKind: "alias", isCorrection: true };
        }
        if (aliasCodeHit) {
            return { score: 920, matchKind: "alias", isCorrection: true };
        }
        if (
            pq.aliasCompact.length >= 3 &&
            (meta.nameCompact.startsWith(pq.aliasCompact) ||
                (pq.aliasStrict.length >= 3 && meta.phoneticStrict.startsWith(pq.aliasStrict)))
        ) {
            return { score: 820, matchKind: "alias", isCorrection: true };
        }
    }

    // --- 4. Exact Strict Sri Lankan Phonetic match (full name OR parenthetical alias) ---
    if (!isNumeric && qStrict.length >= 3) {
        if (meta.phoneticStrict === qStrict || meta.parenStrict.includes(qStrict)) {
            return { score: 880, matchKind: "phonetic", isCorrection: true };
        }
    }

    // --- 5. Exact Loose Sri Lankan Phonetic match (vowel a/e drift, prenasalization mb/b, etc.) ---
    if (!isNumeric && qLoose.length >= 4) {
        if (meta.phoneticLoose === qLoose || meta.parenLoose.includes(qLoose)) {
            return { score: 830, matchKind: "phonetic", isCorrection: true };
        }
    }

    // --- 6. Literal Prefix / Postcode Prefix / Short Code Prefix / Exact Token ---
    const isCodePrefix =
        meta.codeLower !== "" &&
        (meta.codeLower.startsWith(qLower) ||
            (codeVariants.length > 0 &&
                codeVariants.some(
                    (v) =>
                        meta.codeLower.startsWith(v) ||
                        (meta.codeStripped !== "" && meta.codeStripped.startsWith(v))
                )));
    const isShortPrefix =
        meta.shortCodeLower !== "" && qLower.length >= 2 && meta.shortCodeLower.startsWith(qLower);

    if (
        meta.nameLower.startsWith(qLower) ||
        (qCompact.length >= 2 && meta.nameCompact.startsWith(qCompact)) ||
        isCodePrefix ||
        isShortPrefix
    ) {
        return {
            score: 770,
            matchKind: isCodePrefix || isShortPrefix ? "code" : "prefix",
            isCorrection: false,
        };
    }

    // Exact match on a non-first token (e.g. "welisara" -> "Mahabage-Welisara", "awissawella" -> "Seethawaka (Awissawella)")
    if (!isNumeric && qCompact.length >= 3 && meta.tokens.includes(qCompact)) {
        return { score: 755, matchKind: "prefix", isCorrection: false };
    }

    // --- 7. Strict Phonetic Prefix & Exact Phonetic Token (e.g. "velam" -> "Welamboda", "velisara" -> "Mahabage-Welisara") ---
    if (!isNumeric && qStrict.length >= 3) {
        if (meta.phoneticStrict.startsWith(qStrict)) {
            return { score: 720, matchKind: "phonetic", isCorrection: true };
        }
        if (meta.tokensStrict.includes(qStrict)) {
            return { score: 710, matchKind: "phonetic", isCorrection: true };
        }
        if (
            qStrict.length >= 4 &&
            meta.tokensStrict.some((t) => t.startsWith(qStrict))
        ) {
            return { score: 690, matchKind: "phonetic", isCorrection: true };
        }
    }

    // --- 8. Multi-token match (e.g. "kandy south", "kottawa galle", "nuvara eliya") ---
    const multiTokenScore = scoreMultiTokenMatch(meta, pq);
    if (multiTokenScore) {
        return multiTokenScore;
    }

    // --- 9. Loose Phonetic Prefix & Loose Phonetic Token (e.g. "wellaw" -> "Wallawatta", "malab" -> "Malambe") ---
    if (!isNumeric && qLoose.length >= 4) {
        if (meta.phoneticLoose.startsWith(qLoose)) {
            return { score: 650, matchKind: "phonetic", isCorrection: true };
        }
        if (meta.tokensLoose.includes(qLoose)) {
            return { score: 640, matchKind: "phonetic", isCorrection: true };
        }
    }

    // --- 10. Literal Substring & Postcode Contains ---
    const isCodeContains =
        meta.codeLower !== "" &&
        (meta.codeLower.includes(qLower) ||
            (codeVariants.length > 0 && codeVariants.some((v) => meta.codeLower.includes(v))));

    if (
        meta.nameLower.includes(qLower) ||
        (qCompact.length >= 3 && meta.nameCompact.includes(qCompact)) ||
        isCodeContains
    ) {
        return { score: 590, matchKind: isCodeContains ? "code" : "contains", isCorrection: false };
    }

    // Strict phonetic substring for longer queries (>= 5 chars)
    if (!isNumeric && qStrict.length >= 5 && meta.phoneticStrict.includes(qStrict)) {
        return { score: 560, matchKind: "phonetic", isCorrection: true };
    }

    // --- 11. Damerau-Levenshtein Fuzzy Match (scored by edit distance & length proximity!) ---
    if (!isNumeric && qStrict.length >= 4 && !/\d/.test(qStrict)) {
        const maxDist = qStrict.length >= 7 ? 2 : 1;
        let bestDist = maxDist + 1;
        let bestLenDiff = 99;
        let isExactWordMatch = false;

        // 11a. Full phoneticStrict comparison
        if (Math.abs(meta.phoneticStrict.length - qStrict.length) <= maxDist) {
            const d = boundedDamerauLevenshtein(qStrict, meta.phoneticStrict, maxDist);
            if (d < bestDist) {
                bestDist = d;
                bestLenDiff = Math.abs(meta.phoneticStrict.length - qStrict.length);
                isExactWordMatch = true;
            }
        }

        // 11b. Full phoneticLoose comparison (catches compound typos like "walachchenai" -> "Valaichenai" or "kegall" -> "Kegalle")
        if (bestDist > 1 && qLoose.length >= 5 && Math.abs(meta.phoneticLoose.length - qLoose.length) <= maxDist) {
            const dLoose = boundedDamerauLevenshtein(qLoose, meta.phoneticLoose, maxDist);
            if (dLoose < bestDist) {
                bestDist = dLoose;
                bestLenDiff = Math.abs(meta.phoneticLoose.length - qLoose.length) + 1;
                isExactWordMatch = true;
            }
        }

        // 11c. Individual word tokens (e.g. "Mahabage-Welisara", "Seethawaka (Awissawella)", "Colombo GPO")
        if (bestDist > 1) {
            for (const tok of meta.tokensStrict) {
                if (tok.length < 4 || Math.abs(tok.length - qStrict.length) > maxDist) continue;
                const dTok = boundedDamerauLevenshtein(qStrict, tok, Math.min(maxDist, bestDist - 1));
                if (dTok < bestDist) {
                    bestDist = dTok;
                    bestLenDiff = Math.abs(tok.length - qStrict.length);
                    isExactWordMatch = true;
                }
            }
        }

        // 11d. Prefix fuzzy match (e.g. "colobo" -> "colombogpo", "nugegod" -> "nugegoda", "welabod" -> "welamboda")
        if (bestDist > 1 && meta.phoneticStrict.length > qStrict.length) {
            // Fast character-overlap guard on first 2 chars to keep prefix fuzzy razor-sharp
            const q0 = qStrict.charCodeAt(0);
            const q1 = qStrict.charCodeAt(1);
            const t0 = meta.phoneticStrict.charCodeAt(0);
            const t1 = meta.phoneticStrict.length > 1 ? meta.phoneticStrict.charCodeAt(1) : -1;
            if (q0 === t0 || q0 === t1 || q1 === t0) {
                const prefixMax = qStrict.length >= 8 ? 2 : 1;
                const dPref = bestPrefixEditDistance(
                    qStrict,
                    meta.phoneticStrict,
                    Math.min(prefixMax, bestDist - 1)
                );
                if (dPref < bestDist) {
                    bestDist = dPref;
                    bestLenDiff = Math.min(12, Math.abs(meta.phoneticStrict.length - qStrict.length));
                    isExactWordMatch = false;
                }
            }
        }

        if (bestDist <= maxDist) {
            // Distance 1 full-word match (~535) strongly beats distance 2 (~440) and long prefix fuzzy (~485)
            const base = isExactWordMatch ? 545 : 510;
            const distPenalty = (bestDist - 1) * 95;
            const lenPenalty = Math.min(25, bestLenDiff * 3);
            // Extra bonus when starting phonetic letter matches (so "mahargama" -> "Maharagama" beats "Ahangama" decisively)
            const sameStartBonus =
                meta.phoneticStrict.charCodeAt(0) === qStrict.charCodeAt(0) ? 18 : 0;
            const finalScore = base - distPenalty - lenPenalty + sameStartBonus;
            return {
                score: finalScore,
                matchKind: "fuzzy",
                isCorrection: true,
            };
        }
    }

    // --- 12. Division match (ALWAYS ranked below name/phonetic/fuzzy matches!) ---
    if (meta.divisionLower) {
        if (meta.divisionLower === qLower || (qCompact.length >= 3 && meta.divisionCompact === qCompact)) {
            return { score: 340, matchKind: "division", isCorrection: false };
        }
        if (qStrict.length >= 4 && meta.divisionStrict === qStrict) {
            return { score: 330, matchKind: "division", isCorrection: false };
        }
        if (
            meta.divisionLower.includes(qLower) ||
            (qCompact.length >= 3 && meta.divisionCompact.includes(qCompact))
        ) {
            return { score: 310, matchKind: "division", isCorrection: false };
        }
    }

    return null;
}

export interface RankedOfficeResult<T> {
    item: T;
    meta: SearchableOfficeMeta;
    score: number;
    matchKind: SearchMatchKind;
    isCorrection: boolean;
}

/**
 * Comparator for scored office matches:
 * 1. Higher match score first (with a small ±20 band where primary Main POs beat sub-qualifiers like Hospital/Secretariat)
 * 2. Lower officePriority (Main PO with 5-digit postcode before Sub PO / empty postcode / Bazaar / Hospital)
 * 3. Shorter name length (closer to query)
 * 4. Alphabetical order
 */
export function compareRankedOfficeResults<T>(
    a: RankedOfficeResult<T>,
    b: RankedOfficeResult<T>
): number {
    if (b.score !== a.score) return b.score - a.score;
    if (a.meta.officePriority !== b.meta.officePriority) {
        return a.meta.officePriority - b.meta.officePriority;
    }
    if (a.meta.name.length !== b.meta.name.length) {
        return a.meta.name.length - b.meta.name.length;
    }
    return a.meta.name.localeCompare(b.meta.name);
}

/**
 * Derives helpful "Did you mean?" or "Also matches" suggestions from ranked results.
 * - "did_you_mean": when top hit is a phonetic, alias, or fuzzy match (e.g. "velimada" -> "Welimada",
 *   "kaluthara" -> "Kalutara", "meegamuwa" -> "Negombo").
 * - "also_matches": when top hit is literal, AND a distinct phonetic-twin spelling also matched
 *   strongly (e.g. "velamboda" -> also matches "Welamboda").
 */
export function computeSearchSuggestions<T>(
    pq: PreparedOfficeQuery,
    ranked: RankedOfficeResult<T>[],
    maxSuggestions = 2
): SearchSuggestionHint[] {
    if (
        ranked.length === 0 ||
        pq.isNumeric ||
        pq.qCompact.length < 3 ||
        pq.qLower.length < 3
    ) {
        return [];
    }

    const top = ranked[0];
    // Never suggest spelling corrections for exact postcode or short-code lookups
    if (top.matchKind === "code") {
        return [];
    }

    const startsLiterally = (meta: SearchableOfficeMeta): boolean =>
        meta.nameLower.startsWith(pq.qLower) ||
        (pq.qCompact.length >= 2 && meta.nameCompact.startsWith(pq.qCompact));

    const suggestions: SearchSuggestionHint[] = [];
    const seenNames = new Set<string>([pq.qLower, pq.qCompact]);

    const isRedundantVariant = (candidateLower: string): boolean => {
        for (const existing of suggestions) {
            const exLower = existing.term.toLowerCase();
            if (
                candidateLower.startsWith(`${exLower} `) ||
                candidateLower.startsWith(`${exLower}-`) ||
                exLower.startsWith(`${candidateLower} `) ||
                exLower.startsWith(`${candidateLower}-`)
            ) {
                return true;
            }
        }
        return false;
    };

    const pushCandidate = (
        meta: SearchableOfficeMeta,
        kind: "did_you_mean" | "also_matches"
    ) => {
        const key = meta.nameLower;
        if (seenNames.has(key) || seenNames.has(meta.nameCompact)) return;
        if (isRedundantVariant(key)) return;
        seenNames.add(key);
        seenNames.add(meta.nameCompact);
        suggestions.push({
            term: meta.name,
            postalCode: meta.postalCode || undefined,
            slug: meta.slug || undefined,
            kind,
        });
    };

    // Case 1: Top result is a correction (phonetic / alias / fuzzy) rather than literal match
    if (top.isCorrection && !startsLiterally(top.meta)) {
        // When top match is an unambiguous high-confidence hit (alias or strict phonetic exact),
        // only include a second suggestion if it matches at the exact same high confidence tier.
        const maxGap = top.score >= 880 ? 0 : 40;
        for (const r of ranked.slice(0, 6)) {
            if (r.score < 460) break;
            if (!r.isCorrection || startsLiterally(r.meta)) continue;
            if (top.score - r.score > maxGap) break;
            pushCandidate(r.meta, "did_you_mean");
            if (suggestions.length >= maxSuggestions) break;
        }
        return suggestions;
    }

    // Case 2: Top result matched literally (e.g. "velamboda" -> "Velamboda", "velam" -> "Velamboda"),
    // check for a high-confidence strict-phonetic twin with a different spelling (e.g. "Welamboda").
    const minTwinScore = top.score >= 900 ? 880 : 720;
    for (const r of ranked.slice(1, 6)) {
        if (r.score < minTwinScore) break;
        if (r.matchKind !== "phonetic" || startsLiterally(r.meta)) continue;
        // For prefix typing ("velam", "kaluth"), only promote a primary main office twin (avoid noisy SPOs)
        if (top.score < 900 && r.meta.officePriority > 0) continue;
        // Avoid suggesting a longer specialized office (e.g. "Ratnapura Hospital" for "rathnapura")
        if (r.meta.name.length > top.meta.name.length + 3 && top.score >= 900) continue;
        pushCandidate(r.meta, "also_matches");
        break;
    }

    return suggestions;
}

/**
 * Generates compact SQL/Postgres search term variants so PostgreSQL API routes
 * (`/api/offices`, `/api/autocomplete`) also catch v/w, th/t, dh/d, double-letter,
 * and Romanized/Sinhala/Tamil alias queries directly in SQL.
 */
export function generateSqlSearchVariants(rawInput: string): string[] {
    const pq = prepareOfficeQuery(rawInput);
    const variants = new Set<string>();

    const add = (val: string) => {
        const clean = val.trim();
        if (clean.length >= 2) {
            variants.add(clean);
        }
    };

    if (pq.cleanedTerm) add(pq.cleanedTerm);
    if (pq.scriptAliasTarget) add(pq.scriptAliasTarget);
    if (pq.romanAlias?.target) add(pq.romanAlias.target);
    if (pq.romanAlias?.postalCode) add(pq.romanAlias.postalCode);

    const base = pq.qLower;
    if (!base || pq.isNumeric) {
        return Array.from(variants).slice(0, 6);
    }

    // 1. v <-> w swaps (leading and all occurrences: velamboda <-> welamboda, veyangoda <-> weyangoda)
    if (base.startsWith("v")) add(`w${base.slice(1)}`);
    if (base.startsWith("w")) add(`v${base.slice(1)}`);
    if (base.includes("v")) add(base.replace(/v/g, "w"));
    if (base.includes("w")) add(base.replace(/w/g, "v"));

    // 2. th <-> t and dh <-> d aspiration toggles
    if (base.includes("th")) add(base.replace(/th/g, "t"));
    if (base.includes("dh")) add(base.replace(/dh/g, "d"));
    if (/(?:^|[^cstdgkpb])t(?!h)/.test(base)) {
        add(base.replace(/t(?!h)/g, "th"));
    }

    // 3. Common vowel/spelling toggles (wellawatta -> wallawatta, tangalla -> tangalle, kegala -> kegalle)
    if (base.startsWith("wel")) add(`wal${base.slice(3)}`);
    if (base.startsWith("vel")) add(`wel${base.slice(3)}`);
    if (base.endsWith("lla")) add(`${base.slice(0, -1)}e`);
    if (base.endsWith("la") && !base.endsWith("lla")) add(`${base.slice(0, -1)}le`);
    if (base.endsWith("wela")) add(`${base.slice(0, -4)}wala`);
    if (base.endsWith("wala")) add(`${base.slice(0, -4)}wela`);
    if (base.endsWith("watta")) add(`${base.slice(0, -1)}e`);
    if (base.endsWith("watte")) add(`${base.slice(0, -1)}a`);

    // 4. Hyphen/space variants ("nuwaraeliya" -> "nuwara-eliya", "jaela" -> "ja-ela")
    if (base.includes(" ")) {
        add(base.replace(/\s+/g, "-"));
    }

    return Array.from(variants).slice(0, 6);
}
