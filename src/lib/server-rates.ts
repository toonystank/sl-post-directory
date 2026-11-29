import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import {
    DEFAULT_RATE_CONFIG,
    mergeWithDefaultConfig,
    type RateConfig,
} from "@/lib/postage-rates";
import {
    getServerRateConfigCache,
    setServerRateConfigCache,
} from "@/lib/server-caches";

const RATE_VARIABLE_KEYS = [
    "rates_domestic_services",
    "rates_ems_zones",
    "rates_ems_countries",
    "rates_extra_fees",
];

const SERVER_RATE_TTL_MS = 1000 * 60 * 5;

export async function getServerRateConfig(): Promise<RateConfig> {
    const cached = getServerRateConfigCache();
    if (cached && Date.now() - cached.builtAt < SERVER_RATE_TTL_MS) {
        return cached.config;
    }

    if (!hasDatabaseUrl) {
        setServerRateConfigCache({ config: DEFAULT_RATE_CONFIG, builtAt: Date.now() });
        return DEFAULT_RATE_CONFIG;
    }

    try {
        const variables = await prisma.siteVariable.findMany({
            where: { key: { in: RATE_VARIABLE_KEYS } },
            select: { key: true, value: true },
        });

        const loaded: Partial<RateConfig> = {};
        for (const v of variables) {
            try {
                if (v.key === "rates_domestic_services") loaded.domesticServices = JSON.parse(v.value);
                if (v.key === "rates_ems_zones") loaded.emsZones = JSON.parse(v.value);
                if (v.key === "rates_ems_countries") loaded.emsCountries = JSON.parse(v.value);
                if (v.key === "rates_extra_fees") loaded.extraFees = JSON.parse(v.value);
            } catch {
                // Ignore malformed JSON variable and keep defaults
            }
        }

        const merged = mergeWithDefaultConfig(loaded);
        setServerRateConfigCache({ config: merged, builtAt: Date.now() });
        return merged;
    } catch {
        return DEFAULT_RATE_CONFIG;
    }
}
