import { redirect } from "next/navigation";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { loadProfileHubServerData } from "@/lib/profile-server";
import ProfileHubClient from "@/components/profile/ProfileHubClient";

export const dynamic = "force-dynamic";

export default async function AccountPage({
    searchParams,
}: {
    searchParams: Promise<{ tab?: string }>;
}) {
    const [session, sp] = await Promise.all([getServerSession(authOptions), searchParams]);
    const sessionUser = session?.user as { id?: string; sessionId?: string } | undefined;

    if (!session || !sessionUser?.id) {
        redirect("/login?callbackUrl=/account");
    }

    const data = await loadProfileHubServerData(sessionUser.id, sessionUser.sessionId);
    if (!data) {
        redirect("/login");
    }

    return (
        <div className="min-h-dvh bg-background py-6 sm:py-10 px-4">
            <ProfileHubClient
                initialProfile={data.profile}
                initialStats={data.stats}
                initialReputation={data.reputation}
                initialBookmarks={data.bookmarks}
                initialSessions={data.sessions}
                initialContributions={data.contributions}
                initialTab={sp.tab}
            />
        </div>
    );
}
