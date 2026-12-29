import { Suspense } from "react";
import { redirect } from "next/navigation";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import AdminPlacesManager from "@/components/admin/AdminPlacesManager";

export const dynamic = "force-dynamic";

export default async function DashboardPlacesPage() {
    const session = await getServerSession(authOptions);
    const user = session?.user as { role?: string } | undefined;

    if (!session || !["SUPER_ADMIN", "ADMIN", "MODERATOR"].includes(user?.role || "")) {
        redirect("/dashboard");
    }

    const canEdit = user?.role === "ADMIN" || user?.role === "SUPER_ADMIN";

    let totalPlaces = 0;
    let indexablePlaces = 0;
    let missingScriptPlaces = 0;

    if (hasDatabaseUrl) {
        const [total, indexable, missing] = await Promise.all([
            prisma.place.count(),
            prisma.place.count({ where: { indexable: true } }),
            prisma.place.count({
                where: {
                    OR: [{ nameSi: null }, { nameSi: "" }, { nameTa: null }, { nameTa: "" }],
                },
            }),
        ]);
        totalPlaces = total;
        indexablePlaces = indexable;
        missingScriptPlaces = missing;
    }

    return (
        <Suspense
            fallback={<div className="h-64 rounded-2xl border border-border bg-card animate-pulse" />}
        >
            <AdminPlacesManager
                canEdit={canEdit}
                stats={{ totalPlaces, indexablePlaces, missingScriptPlaces }}
            />
        </Suspense>
    );
}
