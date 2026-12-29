"use client";

import { useState } from "react";
import { useSearchParams } from "next/navigation";
import { Edit3, Camera, MessageSquare } from "lucide-react";
import ModerationQueue, { type ModerationEditItem } from "@/app/[locale]/dashboard/ModerationQueue";
import PhotoModeration, { type PhotoModerationItem } from "@/app/[locale]/dashboard/PhotoModeration";
import ReviewModeration, { type ReviewModerationItem } from "@/app/[locale]/dashboard/ReviewModeration";
import { cn } from "@/lib/utils";

type QueueTab = "edits" | "photos" | "reviews";

interface QueueClientProps {
    initialEdits: ModerationEditItem[];
    initialPhotos: PhotoModerationItem[];
    initialReviews: ReviewModerationItem[];
}

export default function QueueClient({
    initialEdits,
    initialPhotos,
    initialReviews,
}: QueueClientProps) {
    const searchParams = useSearchParams();
    const rawTab = searchParams.get("tab");
    const defaultTab: QueueTab =
        rawTab === "photos" ? "photos" : rawTab === "reviews" ? "reviews" : "edits";

    const [activeTab, setActiveTab] = useState<QueueTab>(defaultTab);
    const [editsCount, setEditsCount] = useState(initialEdits.length);
    const [pendingPhotosCount, setPendingPhotosCount] = useState(
        initialPhotos.filter((p) => p.status === "PENDING").length
    );
    const [reviewsCount, setReviewsCount] = useState(initialReviews.length);

    return (
        <div className="space-y-5">
            <header>
                <span className="inline-flex items-center rounded-full border border-primary/25 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                    Moderation Studio
                </span>
                <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight mt-2">
                    Triage &amp; Submissions
                </h1>
                <p className="text-sm text-muted-foreground mt-0.5">
                    Inspect visual Before/After diffs, leave moderator feedback, and approve community media &amp; reviews.
                </p>
            </header>

            <div className="grid grid-cols-3 gap-1.5 rounded-2xl border border-border bg-muted/50 p-1.5">
                <button
                    type="button"
                    onClick={() => setActiveTab("edits")}
                    className={cn(
                        "min-h-[42px] rounded-xl px-2 text-xs sm:text-sm font-bold flex items-center justify-center gap-1.5 transition-all",
                        activeTab === "edits"
                            ? "bg-card text-foreground shadow-sm border border-border"
                            : "text-muted-foreground hover:text-foreground"
                    )}
                >
                    <Edit3 className={cn("h-4 w-4 shrink-0", activeTab === "edits" && "text-primary")} />
                    <span>Edits ({editsCount})</span>
                </button>
                <button
                    type="button"
                    onClick={() => setActiveTab("photos")}
                    className={cn(
                        "min-h-[42px] rounded-xl px-2 text-xs sm:text-sm font-bold flex items-center justify-center gap-1.5 transition-all",
                        activeTab === "photos"
                            ? "bg-card text-foreground shadow-sm border border-border"
                            : "text-muted-foreground hover:text-foreground"
                    )}
                >
                    <Camera className={cn("h-4 w-4 shrink-0", activeTab === "photos" && "text-primary")} />
                    <span>Photos ({pendingPhotosCount})</span>
                </button>
                <button
                    type="button"
                    onClick={() => setActiveTab("reviews")}
                    className={cn(
                        "min-h-[42px] rounded-xl px-2 text-xs sm:text-sm font-bold flex items-center justify-center gap-1.5 transition-all",
                        activeTab === "reviews"
                            ? "bg-card text-foreground shadow-sm border border-border"
                            : "text-muted-foreground hover:text-foreground"
                    )}
                >
                    <MessageSquare className={cn("h-4 w-4 shrink-0", activeTab === "reviews" && "text-primary")} />
                    <span>Reviews ({reviewsCount})</span>
                </button>
            </div>

            {activeTab === "edits" && (
                <ModerationQueue
                    initialPendingEdits={initialEdits.length}
                    initialPendingEditItems={initialEdits}
                    onCountChange={setEditsCount}
                />
            )}

            {activeTab === "photos" && (
                <PhotoModeration
                    photos={initialPhotos}
                    onPendingCountChange={setPendingPhotosCount}
                />
            )}

            {activeTab === "reviews" && (
                <ReviewModeration
                    initialPendingReviews={initialReviews.length}
                    initialPendingReviewItems={initialReviews}
                    onCountChange={setReviewsCount}
                />
            )}
        </div>
    );
}
