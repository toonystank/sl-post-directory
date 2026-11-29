import { permanentRedirect } from "next/navigation";
import { buildLocalizedUrl } from "@/lib/site";

export default async function NewsAliasPage({
    params,
}: {
    params: Promise<{ locale: string }>;
}) {
    const { locale } = await params;
    permanentRedirect(buildLocalizedUrl("/blog", locale));
}
