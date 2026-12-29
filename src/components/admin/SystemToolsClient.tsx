"use client";

import * as React from "react";
import { Download, FileUp, Loader2, Database } from "lucide-react";
import { Button } from "@/components/ui/button";
import { showNativeToast } from "@/components/shell/NativeToast";
import ConfirmDialog from "./ConfirmDialog";
import AdToggle from "@/app/[locale]/dashboard/AdToggle";
import MailRoutingBetaToggle from "@/app/[locale]/dashboard/MailRoutingBetaToggle";

export default function SystemToolsClient() {
    const [migrating, setMigrating] = React.useState(false);
    const [confirmMigrate, setConfirmMigrate] = React.useState(false);

    const handleMigrateMarkdown = async () => {
        setMigrating(true);
        try {
            const res = await fetch("/api/admin/blog/migrate", { method: "POST" });
            const data = (await res.json().catch(() => ({}))) as {
                migratedCount?: number;
                error?: string;
            };
            if (res.ok) {
                showNativeToast(`Migrated ${data.migratedCount ?? 0} markdown file(s)`);
                setConfirmMigrate(false);
            } else {
                showNativeToast(data.error || "Migration failed.");
            }
        } catch {
            showNativeToast("Network error during migration.");
        } finally {
            setMigrating(false);
        }
    };

    return (
        <div className="space-y-5 max-w-3xl">
            <header>
                <span className="inline-flex items-center rounded-full border border-primary/25 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                    Super Admin · System
                </span>
                <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight mt-2">
                    System, Feature Flags &amp; Backups
                </h1>
                <p className="text-sm text-muted-foreground mt-0.5">
                    Control sitewide monetization &amp; beta rollouts, download full JSON backups, and sync archives.
                </p>
            </header>

            <AdToggle />

            <MailRoutingBetaToggle />

            <section className="rounded-2xl border border-border bg-card p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-xs">
                <div className="flex items-start gap-3">
                    <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#F5B700]/20 text-[#7A5400] dark:text-[#F5B700]">
                        <Database className="w-5 h-5" />
                    </span>
                    <div>
                        <h2 className="font-heading text-base font-extrabold">
                            Database JSON Snapshot
                        </h2>
                        <p className="text-xs text-muted-foreground mt-0.5">
                            Download all 4,049 post offices and custom fields as a portable JSON backup.
                        </p>
                    </div>
                </div>
                <Button asChild className="h-10 rounded-xl font-bold shrink-0 gap-2">
                    <a href="/api/admin/backup" download>
                        <Download className="w-4 h-4" />
                        <span>Download Backup</span>
                    </a>
                </Button>
            </section>

            <section className="rounded-2xl border border-border bg-card p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-xs">
                <div className="flex items-start gap-3">
                    <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-muted text-foreground">
                        <FileUp className="w-5 h-5" />
                    </span>
                    <div>
                        <h2 className="font-heading text-base font-extrabold">
                            Import Local Markdown Posts
                        </h2>
                        <p className="text-xs text-muted-foreground mt-0.5">
                            One-time import of legacy markdown files from{" "}
                            <code className="font-mono">src/content/blog</code> into PostgreSQL.
                        </p>
                    </div>
                </div>
                <Button
                    type="button"
                    variant="outline"
                    disabled={migrating}
                    onClick={() => setConfirmMigrate(true)}
                    className="h-10 rounded-xl font-bold shrink-0 gap-2"
                >
                    {migrating ? (
                        <Loader2 className="w-4 h-4 animate-spin" />
                    ) : (
                        <FileUp className="w-4 h-4" />
                    )}
                    <span>Run Import</span>
                </Button>
            </section>

            <ConfirmDialog
                open={confirmMigrate}
                onOpenChange={setConfirmMigrate}
                title="Import Local Markdown Posts"
                description="Scan src/content/blog and insert any missing markdown guides into the BlogPost table?"
                confirmLabel="Import Missing Posts"
                loading={migrating}
                onConfirm={handleMigrateMarkdown}
            />
        </div>
    );
}
