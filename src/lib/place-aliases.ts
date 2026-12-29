/**
 * Sinhala, Tamil, Romanized, and Colombo-zone town/district name aliases mapped
 * to canonical English SL Post office names / postal codes.
 * Saved in UTF-8; uses explicit Unicode ranges for script detection.
 */

export const PLACE_ALIASES: Record<string, string> = {
    // 25 Districts
    "කොළඹ": "Colombo",
    "கொழும்பு": "Colombo",
    "ගම්පහ": "Gampaha",
    "கம்பஹா": "Gampaha",
    "කළුතර": "Kalutara",
    "களுத்துறை": "Kalutara",
    "මහනුවර": "Kandy",
    "නුවර": "Kandy",
    "கண்டி": "Kandy",
    "මාතලේ": "Matale",
    "மாத்தளை": "Matale",
    "නුවරඑළිය": "Nuwara Eliya",
    "නුවර එළිය": "Nuwara Eliya",
    "நுவரெலியா": "Nuwara Eliya",
    "ගාල්ල": "Galle",
    "காலி": "Galle",
    "මාතර": "Matara",
    "மாத்தறை": "Matara",
    "හම්බන්තොට": "Hambantota",
    "அம்பாந்தோட்டை": "Hambantota",
    "යාපනය": "Jaffna",
    "யாழ்ப்பாணம்": "Jaffna",
    "කිලිනොච්චිය": "Kilinochchi",
    "කිලිනොච්චි": "Kilinochchi",
    "கிளிநொச்சி": "Kilinochchi",
    "මන්නාරම": "Mannar",
    "மன்னார்": "Mannar",
    "වවුනියාව": "Vavuniya",
    "වවුනියා": "Vavuniya",
    "வவுனியா": "Vavuniya",
    "මුලතිව්": "Mullaitivu",
    "முல்லைத்தீவு": "Mullaitivu",
    "මඩකලපුව": "Batticaloa",
    "மட்டக்களப்பு": "Batticaloa",
    "අම්පාර": "Ampara",
    "அம்பாறை": "Ampara",
    "ත්‍රිකුණාමලය": "Trincomalee",
    "திருக்கோணமலை": "Trincomalee",
    "திருகோணமலை": "Trincomalee",
    "කුරුණෑගල": "Kurunegala",
    "குருநாகல்": "Kurunegala",
    "පුත්තලම": "Puttalam",
    "புத்தளம்": "Puttalam",
    "අනුරාධපුරය": "Anuradhapura",
    "අනුරාධපුර": "Anuradhapura",
    "அனுராதபுரம்": "Anuradhapura",
    "පොළොන්නරුව": "Polonnaruwa",
    "பொலன்னறுவை": "Polonnaruwa",
    "බදුල්ල": "Badulla",
    "பதுளை": "Badulla",
    "මොණරාගල": "Monaragala",
    "මොනරාගල": "Monaragala",
    "மொனராகலை": "Monaragala",
    "රත්නපුර": "Rathnapura",
    "රත්නපුරය": "Rathnapura",
    "இரத்தினபுரி": "Rathnapura",
    "කෑගල්ල": "Kegalle",
    "கேகாலை": "Kegalle",

    // Major Towns & Popular Suburbs
    "මීගමුව": "Negombo",
    "நீர்கொழும்பு": "Negombo",
    "නුගේගොඩ": "Nugegoda",
    "நுகேகொடை": "Nugegoda",
    "දෙහිවල": "Dehiwala",
    "தெஹிவளை": "Dehiwala",
    "ගල්කිස්ස": "Mount Lavinia",
    "கல்கிசை": "Mount Lavinia",
    "මොරටුව": "Moratuwa",
    "மொரட்டுவை": "Moratuwa",
    "මහරගම": "Maharagama",
    "மகரகம": "Maharagama",
    "කැළණිය": "Kelaniya",
    "කැලණිය": "Kelaniya",
    "களனி": "Kelaniya",
    "පානදුර": "Panadura",
    "பாணந்துறை": "Panadura",
    "පේරාදෙණිය": "Peradeniya",
    "பேராதனை": "Peradeniya",
    "කටුගස්තොට": "Katugastota",
    "கட்டுகஸ்தோட்டை": "Katugastota",
    "ගම්පොළ": "Gampola",
    "ගම්පොල": "Gampola",
    "கம்பளை": "Gampola",
    "හලාවත": "Chilaw",
    "சிலாபம்": "Chilaw",
    "හැටන්": "Hatton",
    "ஹட்டன்": "Hatton",
    "බණ්ඩාරවෙල": "Bandarawela",
    "பண்டாரவளை": "Bandarawela",
    "ඇඹිලිපිටිය": "Embilipitiya",
    "எம்பிலிப்பிட்டிய": "Embilipitiya",
    "වැලඹොඩ": "Welamboda",
    "වෙලඹොඩ": "Welamboda",
    "වැලිමඩ": "Welimada",
    "வெலிமடை": "Welimada",
    "වැලිගම": "Weligama",
    "வெலிகமை": "Weligama",
    "වත්තල": "Wattala",
    "வத்தளை": "Wattala",
    "වේයන්ගොඩ": "Veyangoda",
    "අවිස්සාවේල්ල": "Awissawella",
    "அவிசாவளை": "Awissawella",
    "හෝමාගම": "Homagama",
    "ஹோமாகம": "Homagama",
    "කඩවත": "Kadawata",
    "කිරිබත්ගොඩ": "Kiribathgoda",
    "පිළියන්දල": "Piliyandala",
    "බත්තරමුල්ල": "Battaramulla",
    "මාලබේ": "Malambe",
    "කෝට්ටේ": "Sri Jayawardhanapura",
    "ශ්‍රී ජයවර්ධනපුර": "Sri Jayawardhanapura",
    "මතුගම": "Mathugama",
    "හොරණ": "Horana",
    "බෙන්තොට": "Bentota",
    "තංගල්ල": "Tangalle",
    "தங்காலை": "Tangalle",
    "දඹුල්ල": "Dambulla",
    "தம்புள்ளை": "Dambulla",
    "තිස්සමහාරාමය": "Tissamaharama",
    "තිස්සමහාරාම": "Tissamaharama",
    "වැල්ලවත්ත": "Wallawatta",
    "வெள்ளவத்தை": "Wallawatta",
    "පිටකොටුව": "Pettah",
    "புறக்கோட்டை": "Pettah",
    "බොරැල්ල": "Borella",
    "பொரள்ளை": "Borella",
    "කොල්ලුපිටිය": "Kollupitiya",
    "கொள்ளுப்பிட்டி": "Kollupitiya",
    "මරදාන": "Maradana",
    "மருதானை": "Maradana",
    "කොටහේන": "Kotahena",
    "கொட்டாஞ்சேனை": "Kotahena",
    "ජා-ඇල": "Ja-Ela",
    "ජා ඇල": "Ja-Ela",
    "කඩුවෙල": "Kaduwela",
    "නාවලපිටිය": "Nawalapitiya",
    "நாவலப்பிட்டி": "Nawalapitiya",
    "කඩුගන්නාව": "Kadugannawa",
    "කල්මුනේ": "Kalmunai",
    "கல்முனை": "Kalmunai",
    "අක්කරපත්තුව": "Akkaraipattu",
    "அக்கரைப்பற்று": "Akkaraipattu",
    "චාවකච්චේරි": "Chavakachcheri",
    "சாவகச்சேரி": "Chavakachcheri",
    "පේදුරුතුඩුව": "Point Pedro",
    "பருத்தித்துறை": "Point Pedro",
    "කාත්තන්කුඩි": "Kattankudy",
    "காத்தான்குடி": "Kattankudy",
    "මහියංගණය": "Mahiyangana",
    "මහියංගනය": "Mahiyangana",
    "මිහින්තලේ": "Mihinthale",
    "කටුනායක": "Katunayake",
};

export interface RomanizedPlaceAlias {
    /** Canonical office name to search for */
    target: string;
    /** Optional 5-digit postal code to boost/pin (e.g. Colombo 01–15) */
    postalCode?: string;
}

/**
 * Romanized Sinhala/Tamil names, historic/colloquial town names, and Colombo 01–15
 * postal zones whose spelling diverges significantly from the official SL Post listing.
 * Keys are lowercase, trimmed, with punctuation collapsed to single spaces.
 */
export const ROMANIZED_PLACE_ALIASES: Record<string, RomanizedPlaceAlias> = {
    // Colombo 01 – 15 postal zones
    "colombo 1": { target: "Colombo G. P. O.", postalCode: "00100" },
    "colombo 01": { target: "Colombo G. P. O.", postalCode: "00100" },
    "colombo fort": { target: "Colombo G. P. O.", postalCode: "00100" },
    "colombo 2": { target: "Slave Island", postalCode: "00200" },
    "colombo 02": { target: "Slave Island", postalCode: "00200" },
    "kompannaveediya": { target: "Slave Island", postalCode: "00200" },
    "kompanna veediya": { target: "Slave Island", postalCode: "00200" },
    "kompanna weediya": { target: "Slave Island", postalCode: "00200" },
    "colombo 3": { target: "Kollupitiya", postalCode: "00300" },
    "colombo 03": { target: "Kollupitiya", postalCode: "00300" },
    "colpetty": { target: "Kollupitiya", postalCode: "00300" },
    "colombo 4": { target: "Bambalapitiya", postalCode: "00400" },
    "colombo 04": { target: "Bambalapitiya", postalCode: "00400" },
    "bamba": { target: "Bambalapitiya", postalCode: "00400" },
    "colombo 5": { target: "Havelock Town", postalCode: "00500" },
    "colombo 05": { target: "Havelock Town", postalCode: "00500" },
    "colombo 6": { target: "Wallawatta", postalCode: "00600" },
    "colombo 06": { target: "Wallawatta", postalCode: "00600" },
    "wellawatta": { target: "Wallawatta", postalCode: "00600" },
    "wellawatte": { target: "Wallawatta", postalCode: "00600" },
    "welawatta": { target: "Wallawatta", postalCode: "00600" },
    "welawatte": { target: "Wallawatta", postalCode: "00600" },
    "vellawatta": { target: "Wallawatta", postalCode: "00600" },
    "vellawatte": { target: "Wallawatta", postalCode: "00600" },
    "colombo 7": { target: "Cinnamon-Gardens", postalCode: "00700" },
    "colombo 07": { target: "Cinnamon-Gardens", postalCode: "00700" },
    "kurunduwatta": { target: "Cinnamon-Gardens", postalCode: "00700" },
    "kurunduwatte": { target: "Cinnamon-Gardens", postalCode: "00700" },
    "colombo 8": { target: "Borella", postalCode: "00800" },
    "colombo 08": { target: "Borella", postalCode: "00800" },
    "colombo 9": { target: "Dematagoda", postalCode: "00900" },
    "colombo 09": { target: "Dematagoda", postalCode: "00900" },
    "colombo 10": { target: "Maradana", postalCode: "01000" },
    "colombo 11": { target: "Pettah", postalCode: "01100" },
    "pitakotuwa": { target: "Pettah", postalCode: "01100" },
    "pitakotuva": { target: "Pettah", postalCode: "01100" },
    "colombo 12": { target: "Colombo Courts", postalCode: "01200" },
    "hulftsdorp": { target: "Colombo Courts", postalCode: "01200" },
    "aluthkade": { target: "Colombo Courts", postalCode: "01200" },
    "alutkade": { target: "Colombo Courts", postalCode: "01200" },
    "colombo 13": { target: "Kotahena", postalCode: "01300" },
    "colombo 14": { target: "Grandpass", postalCode: "01400" },
    "colombo 15": { target: "Mutwal (Modara)", postalCode: "01500" },
    "modara": { target: "Mutwal (Modara)", postalCode: "01500" },
    "mutwal": { target: "Mutwal (Modara)", postalCode: "01500" },

    // Romanized Sinhala / Tamil / Historic / Colloquial Names
    "meegamuwa": { target: "Negombo", postalCode: "11500" },
    "migamuwa": { target: "Negombo", postalCode: "11500" },
    "meegamuva": { target: "Negombo", postalCode: "11500" },
    "neerkolumbu": { target: "Negombo", postalCode: "11500" },
    "neerkolumpu": { target: "Negombo", postalCode: "11500" },
    "halawatha": { target: "Chilaw", postalCode: "61000" },
    "halawata": { target: "Chilaw", postalCode: "61000" },
    "halavatha": { target: "Chilaw", postalCode: "61000" },
    "silabam": { target: "Chilaw", postalCode: "61000" },
    "silapam": { target: "Chilaw", postalCode: "61000" },
    "mahanuwara": { target: "Kandy", postalCode: "20000" },
    "mahanuvara": { target: "Kandy", postalCode: "20000" },
    "nuwara": { target: "Kandy", postalCode: "20000" },
    "senkadagala": { target: "Kandy", postalCode: "20000" },
    "kolamba": { target: "Colombo" },
    "kolomba": { target: "Colombo" },
    "kolumbu": { target: "Colombo" },
    "cmb": { target: "Colombo" },
    "yapanaya": { target: "Jaffna", postalCode: "40000" },
    "yapane": { target: "Jaffna", postalCode: "40000" },
    "yalpanam": { target: "Jaffna", postalCode: "40000" },
    "yazhpanam": { target: "Jaffna", postalCode: "40000" },
    "madakalapuwa": { target: "Batticaloa", postalCode: "30000" },
    "madakalapuva": { target: "Batticaloa", postalCode: "30000" },
    "mattakkalappu": { target: "Batticaloa", postalCode: "30000" },
    "mattakalappu": { target: "Batticaloa", postalCode: "30000" },
    "batti": { target: "Batticaloa", postalCode: "30000" },
    "trikunamalaya": { target: "Trincomalee", postalCode: "31000" },
    "thirikunamalaya": { target: "Trincomalee", postalCode: "31000" },
    "thirukonamalai": { target: "Trincomalee", postalCode: "31000" },
    "tirukonamalai": { target: "Trincomalee", postalCode: "31000" },
    "trinco": { target: "Trincomalee", postalCode: "31000" },
    "galkissa": { target: "Mount Lavinia", postalCode: "10370" },
    "mt lavinia": { target: "Mount Lavinia", postalCode: "10370" },
    "mtlavinia": { target: "Mount Lavinia", postalCode: "10370" },
    "kotte": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "sri jayewardenepura": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "sri jayewardenepura kotte": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "sri jayawardenepura": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "sri jayawardenepura kotte": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "jayewardenepura": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "jayawardenepura": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "jayawardhanapura": { target: "Sri Jayawardhanapura", postalCode: "10100" },
    "malabe": { target: "Malambe", postalCode: "10155" },
    "cme": { target: "Central Mail Exchange", postalCode: "01000" },
    "colombo cme": { target: "Central Mail Exchange", postalCode: "01000" },
    "gpo": { target: "Colombo G. P. O.", postalCode: "00100" },
    "colombo gpo": { target: "Colombo G. P. O.", postalCode: "00100" },
    "mahiyanganaya": { target: "Mahiyangana", postalCode: "90700" },
    "anuradhapuraya": { target: "Anuradhapura", postalCode: "50000" },
    "anuradapuraya": { target: "Anuradhapura", postalCode: "50000" },
    "ratnapuraya": { target: "Rathnapura", postalCode: "70000" },
    "rathnapuraya": { target: "Rathnapura", postalCode: "70000" },
    "kilinochchiya": { target: "Kilinochchi", postalCode: "44000" },
    "vavuniyawa": { target: "Vavuniya", postalCode: "43000" },
    "wawuniyawa": { target: "Vavuniya", postalCode: "43000" },
    "mannarama": { target: "Mannar", postalCode: "41000" },
    "galla": { target: "Galle", postalCode: "80000" },
    "bia": { target: "Katunayake", postalCode: "11450" },
    "peduruthuduwa": { target: "Point Pedro" },
    "paruthithurai": { target: "Point Pedro" },
    "avissawella": { target: "Seethawaka (Awissawella)", postalCode: "10700" },
    "awissawella": { target: "Seethawaka (Awissawella)", postalCode: "10700" },
};

const SCRIPT_LETTER_REGEX = /[\u0D80-\u0DFF\u0B80-\u0BFF]/;
export const HAS_INDIC_SCRIPT_REGEX = /[\u0D80-\u0DFF\u0B80-\u0BFF]/;

export function normalizeScriptText(input: string): string {
    return input
        .normalize("NFC")
        .replace(/[\u200C\u200D]/g, "")
        .replace(/[.,;:]+/g, " ")
        .replace(/\s+/g, " ")
        .trim();
}

const NORMALIZED_ALIAS_MAP = new Map<string, string>();
const SORTED_ALIASES: Array<{ alias: string; englishName: string }> = [];

for (const [rawAlias, englishName] of Object.entries(PLACE_ALIASES)) {
    const norm = normalizeScriptText(rawAlias);
    if (!norm) continue;
    if (!NORMALIZED_ALIAS_MAP.has(norm)) {
        NORMALIZED_ALIAS_MAP.set(norm, englishName);
        SORTED_ALIASES.push({ alias: norm, englishName });
    }
}

SORTED_ALIASES.sort((a, b) => b.alias.length - a.alias.length);

export function resolveAlias(term: string): string | null {
    const norm = normalizeScriptText(term);
    if (!norm) return null;
    const exact = NORMALIZED_ALIAS_MAP.get(norm);
    if (exact) return exact;

    // Support prefix lookup while typing Sinhala or Tamil town names (e.g. "මහනුව" -> "Kandy")
    if (HAS_INDIC_SCRIPT_REGEX.test(norm) && norm.length >= 2) {
        let bestPrefix: { alias: string; englishName: string } | null = null;
        for (const entry of SORTED_ALIASES) {
            if (entry.alias.startsWith(norm)) {
                if (!bestPrefix || entry.alias.length < bestPrefix.alias.length) {
                    bestPrefix = entry;
                }
            }
        }
        if (bestPrefix) return bestPrefix.englishName;
    }

    return null;
}

const COLOMBO_ZONE_SHORT_RE = /^(?:col|cmb)\s*0?([1-9]|1[0-5])$/;

/**
 * Resolves Romanized Sinhala/Tamil, colloquial, historic, and Colombo 01–15 zone aliases.
 */
export function resolveRomanizedAlias(term: string): RomanizedPlaceAlias | null {
    const norm = term
        .toLowerCase()
        .replace(/[.,;:_-]+/g, " ")
        .replace(/\s+/g, " ")
        .trim();
    if (!norm) return null;

    const direct = ROMANIZED_PLACE_ALIASES[norm];
    if (direct) return direct;

    // Handle shorthand "col 7", "cmb 03", "colombo07", etc.
    const compactZoneMatch = norm.match(/^(?:colombo|col|cmb)\s*0?([1-9]|1[0-5])$/);
    if (compactZoneMatch) {
        const key = `colombo ${compactZoneMatch[1]}`;
        if (ROMANIZED_PLACE_ALIASES[key]) {
            return ROMANIZED_PLACE_ALIASES[key];
        }
    }

    const shortMatch = norm.match(COLOMBO_ZONE_SHORT_RE);
    if (shortMatch) {
        const key = `colombo ${shortMatch[1]}`;
        if (ROMANIZED_PLACE_ALIASES[key]) {
            return ROMANIZED_PLACE_ALIASES[key];
        }
    }

    return null;
}

export interface AliasMatch {
    alias: string;
    englishName: string;
    index: number;
}

/**
 * Finds Sinhala/Tamil town aliases in arbitrary text at script-letter boundaries,
 * preferring longest matches first and avoiding partial overlaps inside compound names.
 */
export function findAliasesInText(text: string): AliasMatch[] {
    if (!text || !HAS_INDIC_SCRIPT_REGEX.test(text)) return [];

    const cleaned = text.normalize("NFC").replace(/[\u200C\u200D]/g, "");
    const matches: AliasMatch[] = [];
    const occupied: Array<[number, number]> = [];

    const overlapsOccupied = (start: number, end: number) =>
        occupied.some(([s, e]) => start < e && end > s);

    for (const { alias, englishName } of SORTED_ALIASES) {
        let searchFrom = 0;
        while (searchFrom < cleaned.length) {
            const idx = cleaned.indexOf(alias, searchFrom);
            if (idx === -1) break;
            const end = idx + alias.length;

            const prevCh = idx > 0 ? cleaned[idx - 1] : "";
            const nextCh = end < cleaned.length ? cleaned[end] : "";
            const prevIsScript = prevCh ? SCRIPT_LETTER_REGEX.test(prevCh) : false;
            const nextIsScript = nextCh ? SCRIPT_LETTER_REGEX.test(nextCh) : false;

            if (!prevIsScript && !nextIsScript && !overlapsOccupied(idx, end)) {
                occupied.push([idx, end]);
                matches.push({ alias, englishName, index: idx });
            }
            searchFrom = idx + 1;
        }
    }

    matches.sort((a, b) => a.index - b.index);
    return matches;
}
