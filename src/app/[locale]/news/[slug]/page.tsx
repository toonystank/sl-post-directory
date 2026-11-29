import { permanentRedirect } from "next/navigation";
import { buildLocalizedUrl } from "@/lib/site";

export default async function NewsArticleAliasPage({
    params,
}: {
    params: Promise<{ locale: string; slug: string }>;
}) {
    const { locale, slug } = await params;
    permanentRedirect(buildLocalizedUrl(`/blog/${encodeURIComponent(slug)}`, locale));
}
