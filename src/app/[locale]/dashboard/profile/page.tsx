import { redirect } from "next/navigation";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { loadProfileHubServerData } from "@/lib/profile-server";
import ProfileHubClient from "@/components/profile/ProfileHubClient";

export default async function ProfileSettingsPage({
    searchParams,
}: {
    searchParams: Promise<{ tab?: string }>;
}) {
    const [session, sp] = await Promise.all([getServerSession(authOptions), searchParams]);
    const sessionUser = session?.user as { id?: string; sessionId?: string } | undefined;

    if (!session || !sessionUser?.id) {
        redirect("/login");
    }

    const data = await loadProfileHubServerData(sessionUser.id, sessionUser.sessionId);
    if (!data) {
        redirect("/login");
    }

    return (
        <ProfileHubClient
            initialProfile={data.profile}
            initialStats={data.stats}
            initialReputation={data.reputation}
            initialBookmarks={data.bookmarks}
            initialSessions={data.sessions}
            initialContributions={data.contributions}
            initialTab={sp.tab}
        />
    );
}
