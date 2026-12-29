"use client";

import { useMemo, useState } from "react";
import { useSession } from "next-auth/react";
import {
    UserPlus,
    Trash2,
    KeyRound,
    ShieldOff,
    MailCheck,
    RefreshCw,
    Route,
    Search,
    Ban,
    CheckCircle2,
    LogOut,
    SlidersHorizontal,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
    Select,
    SelectContent,
    SelectItem,
    SelectTrigger,
    SelectValue,
} from "@/components/ui/select";
import { Sheet, SheetContent } from "@/components/shell/Sheet";
import { showNativeToast } from "@/components/shell/NativeToast";
import ConfirmDialog from "@/components/admin/ConfirmDialog";
import { cn } from "@/lib/utils";

type Role = "SUPER_ADMIN" | "ADMIN" | "MODERATOR" | "CONTRIBUTOR";

export interface AdminUserRow {
    id: string;
    name: string;
    email: string;
    role: string;
    status: string;
    district?: string | null;
    twoFactorEnabled?: boolean;
    emailVerified?: string | null;
    mailRoutingBetaEnabled?: boolean;
    lastLoginAt?: string | null;
    createdAt?: string;
    editsCount?: number;
    activeSessionsCount?: number;
}

type StatusFilter = "ALL" | "ACTIVE" | "SUSPENDED" | "UNVERIFIED" | "NO_2FA";

export default function UserManagementTable({
    initialUsers,
}: {
    initialUsers: AdminUserRow[];
}) {
    const { data: session, update } = useSession();
    const [users, setUsers] = useState<AdminUserRow[]>(initialUsers);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const [searchQuery, setSearchQuery] = useState("");
    const [roleFilter, setRoleFilter] = useState<string>("ALL");
    const [statusFilter, setStatusFilter] = useState<StatusFilter>("ALL");

    const [showCreateForm, setShowCreateForm] = useState(false);
    const [newUserName, setNewUserName] = useState("");
    const [newUserEmail, setNewUserEmail] = useState("");
    const [newUserPassword, setNewUserPassword] = useState("");
    const [newUserRole, setNewUserRole] = useState<Role>("MODERATOR");

    const [selectedUser, setSelectedUser] = useState<AdminUserRow | null>(null);
    const [tempPassword, setTempPassword] = useState("");

    const [confirmAction, setConfirmAction] = useState<{
        type: "delete" | "reset2fa" | "verifyEmail" | "suspend" | "revokeSessions";
        user: AdminUserRow;
    } | null>(null);

    const currentUserId = (session?.user as { id?: string } | undefined)?.id;

    const filteredUsers = useMemo(() => {
        const q = searchQuery.trim().toLowerCase();
        return users.filter((u) => {
            if (roleFilter !== "ALL" && u.role !== roleFilter) return false;
            if (statusFilter === "ACTIVE" && u.status !== "ACTIVE") return false;
            if (statusFilter === "SUSPENDED" && u.status !== "SUSPENDED") return false;
            if (statusFilter === "UNVERIFIED" && Boolean(u.emailVerified)) return false;
            if (statusFilter === "NO_2FA" && Boolean(u.twoFactorEnabled)) return false;
            if (
                q &&
                !u.name.toLowerCase().includes(q) &&
                !u.email.toLowerCase().includes(q) &&
                !(u.district || "").toLowerCase().includes(q)
            ) {
                return false;
            }
            return true;
        });
    }, [users, searchQuery, roleFilter, statusFilter]);

    const syncUser = (id: string, patch: Partial<AdminUserRow>) => {
        setUsers((prev) => prev.map((u) => (u.id === id ? { ...u, ...patch } : u)));
        setSelectedUser((prev) => (prev && prev.id === id ? { ...prev, ...patch } : prev));
    };

    const handleCreateUser = async (e: React.FormEvent) => {
        e.preventDefault();
        setLoading(true);
        setError("");
        try {
            const res = await fetch("/api/admin/users", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: newUserName.trim(),
                    email: newUserEmail.trim(),
                    password: newUserPassword,
                    role: newUserRole,
                }),
            });

            if (res.ok) {
                const data = (await res.json()) as { user: AdminUserRow };
                setUsers((prev) => [
                    {
                        ...data.user,
                        status: data.user.status || "ACTIVE",
                        editsCount: 0,
                        activeSessionsCount: 0,
                    },
                    ...prev,
                ]);
                showNativeToast(`Created ${data.user.email}`);
                setNewUserName("");
                setNewUserEmail("");
                setNewUserPassword("");
                setShowCreateForm(false);
            } else {
                const err = (await res.json().catch(() => ({}))) as { error?: string };
                setError(err.error || "Failed to create user.");
            }
        } catch {
            setError("Network error occurred.");
        } finally {
            setLoading(false);
        }
    };

    const handleUpdateRole = async (userId: string, currentRole: string, newRole: string) => {
        if (currentRole === newRole) return;
        setLoading(true);
        setError("");
        try {
            const res = await fetch(`/api/admin/users/${userId}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ role: newRole }),
            });
            if (res.ok) {
                syncUser(userId, { role: newRole });
                showNativeToast("Role updated");
            } else {
                const err = (await res.json().catch(() => ({}))) as { error?: string };
                showNativeToast(err.error || "Failed to update role.");
            }
        } catch {
            showNativeToast("Network error occurred.");
        } finally {
            setLoading(false);
        }
    };

    const handleToggleMailRouting = async (userId: string, nextValue: boolean) => {
        setLoading(true);
        try {
            const res = await fetch(`/api/admin/users/${userId}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ mailRoutingBetaEnabled: nextValue }),
            });
            if (res.ok) {
                syncUser(userId, { mailRoutingBetaEnabled: nextValue });
                if (currentUserId === userId) await update();
                showNativeToast(
                    nextValue ? "Mail Routing Beta enabled" : "Mail Routing Beta disabled"
                );
            } else {
                const err = (await res.json().catch(() => ({}))) as { error?: string };
                showNativeToast(err.error || "Failed to update Beta setting.");
            }
        } finally {
            setLoading(false);
        }
    };

    const submitResetPassword = async () => {
        if (!selectedUser || tempPassword.length < 8) {
            showNativeToast("Temporary password must be at least 8 characters.");
            return;
        }
        setLoading(true);
        try {
            const res = await fetch(`/api/admin/users/${selectedUser.id}/reset-password`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ newPassword: tempPassword }),
            });
            if (res.ok) {
                showNativeToast(`Password reset for ${selectedUser.email}`);
                setTempPassword("");
            } else {
                const err = (await res.json().catch(() => ({}))) as { error?: string };
                showNativeToast(err.error || "Failed to reset password.");
            }
        } finally {
            setLoading(false);
        }
    };

    const executeConfirmedAction = async () => {
        if (!confirmAction) return;
        const { type, user } = confirmAction;
        setLoading(true);
        try {
            if (type === "delete") {
                const res = await fetch(`/api/admin/users/${user.id}`, { method: "DELETE" });
                if (res.ok) {
                    setUsers((prev) => prev.filter((u) => u.id !== user.id));
                    if (selectedUser?.id === user.id) setSelectedUser(null);
                    showNativeToast("User deleted");
                    setConfirmAction(null);
                } else {
                    const err = (await res.json().catch(() => ({}))) as { error?: string };
                    showNativeToast(err.error || "Failed to delete user.");
                }
            } else if (type === "suspend") {
                const nextStatus = user.status === "SUSPENDED" ? "ACTIVE" : "SUSPENDED";
                const res = await fetch(`/api/admin/users/${user.id}`, {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ status: nextStatus }),
                });
                if (res.ok) {
                    syncUser(user.id, {
                        status: nextStatus,
                        ...(nextStatus === "SUSPENDED" ? { activeSessionsCount: 0 } : {}),
                    });
                    showNativeToast(
                        nextStatus === "SUSPENDED"
                            ? `Suspended ${user.email} & revoked sessions`
                            : `Reactivated ${user.email}`
                    );
                    setConfirmAction(null);
                } else {
                    const err = (await res.json().catch(() => ({}))) as { error?: string };
                    showNativeToast(err.error || "Failed to update account status.");
                }
            } else if (type === "revokeSessions") {
                const res = await fetch(`/api/admin/users/${user.id}`, {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ revokeSessions: true }),
                });
                if (res.ok) {
                    syncUser(user.id, { activeSessionsCount: 0 });
                    showNativeToast(`Revoked all active sessions for ${user.email}`);
                    setConfirmAction(null);
                } else {
                    showNativeToast("Failed to revoke sessions.");
                }
            } else if (type === "reset2fa") {
                const res = await fetch(`/api/admin/users/${user.id}/reset-2fa`, {
                    method: "POST",
                });
                if (res.ok) {
                    syncUser(user.id, { twoFactorEnabled: false });
                    showNativeToast(`2FA disabled for ${user.email}`);
                    setConfirmAction(null);
                } else {
                    showNativeToast("Failed to disable 2FA.");
                }
            } else if (type === "verifyEmail") {
                const res = await fetch(`/api/admin/users/${user.id}/verify-email`, {
                    method: "POST",
                });
                if (res.ok) {
                    syncUser(user.id, { emailVerified: new Date().toISOString() });
                    showNativeToast(`Email verified for ${user.email}`);
                    setConfirmAction(null);
                } else {
                    showNativeToast("Failed to verify email.");
                }
            }
        } finally {
            setLoading(false);
        }
    };

    const generateTempPassword = () => {
        const chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#";
        const randomBytes = new Uint32Array(12);
        crypto.getRandomValues(randomBytes);
        let out = "";
        for (let i = 0; i < 12; i++) out += chars.charAt(randomBytes[i] % chars.length);
        setTempPassword(out);
    };

    return (
        <div className="space-y-5">
            {/* Search, Filter & Issue Access Toolbar */}
            <div className="rounded-2xl border border-border bg-card p-4 shadow-xs space-y-3">
                <div className="flex flex-col md:flex-row gap-3">
                    <div className="relative flex-1">
                        <Search className="w-4 h-4 text-muted-foreground absolute left-3.5 top-3.5" />
                        <Input
                            value={searchQuery}
                            onChange={(e) => setSearchQuery(e.target.value)}
                            placeholder="Search user by name, email, or district..."
                            className="pl-10 h-11 rounded-xl bg-background"
                        />
                    </div>
                    <select
                        value={roleFilter}
                        onChange={(e) => setRoleFilter(e.target.value)}
                        aria-label="Filter by role"
                        className="h-11 rounded-xl border border-input bg-background px-3 text-sm"
                    >
                        <option value="ALL">All Roles</option>
                        <option value="SUPER_ADMIN">Super Admin</option>
                        <option value="ADMIN">Admin</option>
                        <option value="MODERATOR">Moderator</option>
                        <option value="CONTRIBUTOR">Contributor</option>
                    </select>
                    <Button
                        type="button"
                        onClick={() => setShowCreateForm((v) => !v)}
                        className="h-11 rounded-xl font-bold gap-2 shrink-0"
                    >
                        <UserPlus className="w-4 h-4" />
                        <span>{showCreateForm ? "Close Form" : "Issue New Account"}</span>
                    </Button>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap gap-1.5">
                        {(
                            [
                                { id: "ALL", label: `All (${users.length})` },
                                { id: "ACTIVE", label: "Active" },
                                { id: "SUSPENDED", label: "Suspended" },
                                { id: "UNVERIFIED", label: "Unverified" },
                                { id: "NO_2FA", label: "2FA Off" },
                            ] as Array<{ id: StatusFilter; label: string }>
                        ).map((chip) => (
                            <button
                                key={chip.id}
                                type="button"
                                onClick={() => setStatusFilter(chip.id)}
                                className={cn(
                                    "rounded-xl px-3 py-1.5 text-xs font-semibold transition-colors",
                                    statusFilter === chip.id
                                        ? "bg-primary text-primary-foreground"
                                        : "bg-muted text-muted-foreground hover:text-foreground"
                                )}
                            >
                                {chip.label}
                            </button>
                        ))}
                    </div>
                    <span className="font-mono text-xs text-muted-foreground">
                        Showing {filteredUsers.length} account{filteredUsers.length === 1 ? "" : "s"}
                    </span>
                </div>

                {/* Collapsible Issue Access Form */}
                {showCreateForm && (
                    <form
                        onSubmit={handleCreateUser}
                        className="pt-4 mt-2 border-t border-border space-y-3"
                    >
                        {error && (
                            <div className="rounded-xl border border-destructive/30 bg-destructive/10 p-3 text-xs font-medium text-destructive">
                                {error}
                            </div>
                        )}
                        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3 items-end">
                            <div>
                                <label className="block text-[11px] font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Full Name
                                </label>
                                <Input
                                    required
                                    value={newUserName}
                                    onChange={(e) => setNewUserName(e.target.value)}
                                    placeholder="Staff Member"
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-[11px] font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Email
                                </label>
                                <Input
                                    required
                                    type="email"
                                    value={newUserEmail}
                                    onChange={(e) => setNewUserEmail(e.target.value)}
                                    placeholder="staff@lankapost.org"
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-[11px] font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Initial Password
                                </label>
                                <Input
                                    required
                                    type="password"
                                    minLength={8}
                                    value={newUserPassword}
                                    onChange={(e) => setNewUserPassword(e.target.value)}
                                    placeholder="Min 8 chars"
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-[11px] font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Role
                                </label>
                                <Select
                                    value={newUserRole}
                                    onValueChange={(val) => setNewUserRole(val as Role)}
                                >
                                    <SelectTrigger className="h-10 rounded-xl bg-background">
                                        <SelectValue />
                                    </SelectTrigger>
                                    <SelectContent>
                                        <SelectItem value="CONTRIBUTOR">Contributor</SelectItem>
                                        <SelectItem value="MODERATOR">Moderator</SelectItem>
                                        <SelectItem value="ADMIN">Admin</SelectItem>
                                        <SelectItem value="SUPER_ADMIN">Super Admin</SelectItem>
                                    </SelectContent>
                                </Select>
                            </div>
                            <Button
                                type="submit"
                                disabled={loading}
                                className="h-10 rounded-xl font-bold w-full"
                            >
                                Create Account
                            </Button>
                        </div>
                    </form>
                )}
            </div>

            {/* Accounts Directory */}
            <div className="rounded-2xl border border-border bg-card shadow-xs overflow-hidden divide-y divide-border">
                {filteredUsers.map((u) => {
                    const isSelf = u.id === currentUserId;
                    const suspended = u.status === "SUSPENDED";
                    return (
                        <div
                            key={u.id}
                            className="px-4 sm:px-5 py-3.5 flex flex-col md:flex-row md:items-center justify-between gap-3 hover:bg-muted/30 transition-colors"
                        >
                            <div className="flex items-start sm:items-center gap-3 min-w-0">
                                <span
                                    className={cn(
                                        "h-10 w-10 rounded-xl flex items-center justify-center font-heading text-sm font-extrabold shrink-0",
                                        suspended
                                            ? "bg-destructive/15 text-destructive"
                                            : "bg-[#1E1915] text-[#F5B700]"
                                    )}
                                >
                                    {u.name.charAt(0).toUpperCase()}
                                </span>
                                <div className="min-w-0">
                                    <div className="flex flex-wrap items-center gap-1.5">
                                        <p className="text-sm font-bold text-foreground truncate">
                                            {u.name}
                                        </p>
                                        {isSelf && (
                                            <span className="rounded-full bg-primary/10 px-2 py-0.5 font-mono text-[10px] font-bold text-primary">
                                                You
                                            </span>
                                        )}
                                        {suspended ? (
                                            <span className="rounded-full bg-destructive/15 px-2 py-0.5 font-mono text-[10px] font-bold text-destructive">
                                                Suspended
                                            </span>
                                        ) : (
                                            <span className="rounded-full bg-emerald-500/15 px-2 py-0.5 font-mono text-[10px] font-bold text-emerald-700 dark:text-emerald-400">
                                                Active
                                            </span>
                                        )}
                                    </div>
                                    <p className="text-xs text-muted-foreground truncate">
                                        {u.email}
                                    </p>
                                    <div className="mt-1 flex flex-wrap items-center gap-2 font-mono text-[10.5px] text-muted-foreground">
                                        <span
                                            className={cn(
                                                u.twoFactorEnabled &&
                                                    "text-emerald-700 dark:text-emerald-400 font-bold"
                                            )}
                                        >
                                            {u.twoFactorEnabled ? "2FA On" : "2FA Off"}
                                        </span>
                                        <span>·</span>
                                        <span>{u.emailVerified ? "Verified" : "Unverified"}</span>
                                        <span>·</span>
                                        <span>{u.activeSessionsCount ?? 0} sessions</span>
                                        <span>·</span>
                                        <span>{u.editsCount ?? 0} edits</span>
                                    </div>
                                </div>
                            </div>

                            <div className="flex flex-wrap items-center gap-2 shrink-0">
                                <Select
                                    value={u.role}
                                    onValueChange={(val) => void handleUpdateRole(u.id, u.role, val)}
                                    disabled={loading || isSelf}
                                >
                                    <SelectTrigger className="h-9 w-36 rounded-xl bg-background text-xs font-semibold">
                                        <SelectValue />
                                    </SelectTrigger>
                                    <SelectContent>
                                        <SelectItem value="CONTRIBUTOR">Contributor</SelectItem>
                                        <SelectItem value="MODERATOR">Moderator</SelectItem>
                                        <SelectItem value="ADMIN">Admin</SelectItem>
                                        <SelectItem value="SUPER_ADMIN">Super Admin</SelectItem>
                                    </SelectContent>
                                </Select>

                                <Button
                                    type="button"
                                    variant="outline"
                                    size="sm"
                                    onClick={() => {
                                        setSelectedUser(u);
                                        setTempPassword("");
                                    }}
                                    className="h-9 rounded-xl text-xs font-bold gap-1.5"
                                >
                                    <SlidersHorizontal className="w-3.5 h-3.5" />
                                    <span>Manage</span>
                                </Button>
                            </div>
                        </div>
                    );
                })}
            </div>

            {/* Slide-Over User Control & Security Drawer */}
            <Sheet open={!!selectedUser} onOpenChange={(open) => !open && setSelectedUser(null)}>
                <SheetContent
                    title={selectedUser?.name || "Manage User"}
                    description={selectedUser ? `${selectedUser.email} · ${selectedUser.role}` : ""}
                    bodyClassName="space-y-5"
                >
                    {selectedUser && (
                        <>
                            {/* Status & Beta Quick Controls */}
                            <div className="rounded-xl border border-border bg-muted/30 p-4 space-y-3">
                                <div className="flex items-center justify-between">
                                    <div>
                                        <p className="text-xs font-bold text-foreground flex items-center gap-1.5">
                                            <Route className="w-3.5 h-3.5 text-primary" />
                                            Mail Routing Hub (Beta)
                                        </p>
                                        <p className="text-[11px] text-muted-foreground">
                                            Grant early access to internal sorting tools
                                        </p>
                                    </div>
                                    <button
                                        type="button"
                                        role="switch"
                                        aria-checked={Boolean(selectedUser.mailRoutingBetaEnabled)}
                                        disabled={loading}
                                        onClick={() =>
                                            void handleToggleMailRouting(
                                                selectedUser.id,
                                                !selectedUser.mailRoutingBetaEnabled
                                            )
                                        }
                                        className={cn(
                                            "rounded-full px-3 py-1 text-xs font-bold transition-colors",
                                            selectedUser.mailRoutingBetaEnabled
                                                ? "bg-emerald-600 text-white"
                                                : "bg-muted text-muted-foreground border border-border"
                                        )}
                                    >
                                        {selectedUser.mailRoutingBetaEnabled ? "Enabled" : "Off"}
                                    </button>
                                </div>
                            </div>

                            {/* Temporary Password Reset */}
                            <div className="rounded-xl border border-border bg-card p-4 space-y-3">
                                <p className="text-xs font-bold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
                                    <KeyRound className="w-3.5 h-3.5 text-primary" />
                                    Set Temporary Password
                                </p>
                                <div className="flex gap-2">
                                    <Input
                                        type="text"
                                        value={tempPassword}
                                        onChange={(e) => setTempPassword(e.target.value)}
                                        placeholder="Min. 8 characters"
                                        className="h-10 rounded-xl font-mono text-sm bg-background"
                                    />
                                    <Button
                                        type="button"
                                        variant="outline"
                                        onClick={generateTempPassword}
                                        className="h-10 rounded-xl shrink-0"
                                    >
                                        <RefreshCw className="w-4 h-4" />
                                    </Button>
                                </div>
                                <Button
                                    type="button"
                                    disabled={loading || tempPassword.length < 8}
                                    onClick={() => void submitResetPassword()}
                                    className="w-full h-10 rounded-xl font-bold"
                                >
                                    Apply Temporary Password
                                </Button>
                            </div>

                            {/* Security & Enforcement Actions */}
                            <div className="space-y-2">
                                <p className="text-xs font-bold uppercase tracking-wider text-muted-foreground">
                                    Security &amp; Enforcement
                                </p>

                                <Button
                                    type="button"
                                    variant="outline"
                                    disabled={loading}
                                    onClick={() =>
                                        setConfirmAction({
                                            type: "revokeSessions",
                                            user: selectedUser,
                                        })
                                    }
                                    className="w-full h-10 justify-start rounded-xl gap-2 text-xs font-bold"
                                >
                                    <LogOut className="w-4 h-4 text-primary" />
                                    <span>
                                        Revoke All Active Sessions (
                                        {selectedUser.activeSessionsCount ?? 0})
                                    </span>
                                </Button>

                                {!selectedUser.emailVerified && (
                                    <Button
                                        type="button"
                                        variant="outline"
                                        disabled={loading}
                                        onClick={() =>
                                            setConfirmAction({
                                                type: "verifyEmail",
                                                user: selectedUser,
                                            })
                                        }
                                        className="w-full h-10 justify-start rounded-xl gap-2 text-xs font-bold text-emerald-700 dark:text-emerald-400"
                                    >
                                        <MailCheck className="w-4 h-4" />
                                        <span>Force Verify Email Address</span>
                                    </Button>
                                )}

                                {selectedUser.twoFactorEnabled && (
                                    <Button
                                        type="button"
                                        variant="outline"
                                        disabled={loading}
                                        onClick={() =>
                                            setConfirmAction({
                                                type: "reset2fa",
                                                user: selectedUser,
                                            })
                                        }
                                        className="w-full h-10 justify-start rounded-xl gap-2 text-xs font-bold text-amber-700 dark:text-amber-400"
                                    >
                                        <ShieldOff className="w-4 h-4" />
                                        <span>Reset Two-Factor Auth Lockout</span>
                                    </Button>
                                )}

                                {selectedUser.id !== currentUserId && (
                                    <>
                                        <Button
                                            type="button"
                                            variant="outline"
                                            disabled={loading}
                                            onClick={() =>
                                                setConfirmAction({
                                                    type: "suspend",
                                                    user: selectedUser,
                                                })
                                            }
                                            className={cn(
                                                "w-full h-10 justify-start rounded-xl gap-2 text-xs font-bold",
                                                selectedUser.status === "SUSPENDED"
                                                    ? "text-emerald-700 dark:text-emerald-400"
                                                    : "text-amber-700 dark:text-amber-400"
                                            )}
                                        >
                                            {selectedUser.status === "SUSPENDED" ? (
                                                <>
                                                    <CheckCircle2 className="w-4 h-4" />
                                                    <span>Reactivate Account</span>
                                                </>
                                            ) : (
                                                <>
                                                    <Ban className="w-4 h-4" />
                                                    <span>Suspend Account &amp; Sign Out Devices</span>
                                                </>
                                            )}
                                        </Button>

                                        <Button
                                            type="button"
                                            variant="destructive"
                                            disabled={loading}
                                            onClick={() =>
                                                setConfirmAction({
                                                    type: "delete",
                                                    user: selectedUser,
                                                })
                                            }
                                            className="w-full h-10 justify-start rounded-xl gap-2 text-xs font-bold mt-2"
                                        >
                                            <Trash2 className="w-4 h-4" />
                                            <span>Permanently Delete Account</span>
                                        </Button>
                                    </>
                                )}
                            </div>
                        </>
                    )}
                </SheetContent>
            </Sheet>

            <ConfirmDialog
                open={!!confirmAction}
                onOpenChange={(open) => !open && setConfirmAction(null)}
                title={
                    confirmAction?.type === "delete"
                        ? "Delete User Account"
                        : confirmAction?.type === "suspend"
                          ? confirmAction.user.status === "SUSPENDED"
                              ? "Reactivate User Account"
                              : "Suspend User Account"
                          : confirmAction?.type === "revokeSessions"
                            ? "Revoke All Active Sessions"
                            : confirmAction?.type === "reset2fa"
                              ? "Disable Two-Factor Auth"
                              : "Force Verify Email"
                }
                description={
                    confirmAction?.type === "delete"
                        ? `Permanently delete ${confirmAction.user.email} and their action logs?`
                        : confirmAction?.type === "suspend"
                          ? confirmAction.user.status === "SUSPENDED"
                              ? `Restore sign-in access for ${confirmAction.user.email}?`
                              : `Immediately lock ${confirmAction.user.email} out of Web and Android sessions?`
                          : confirmAction?.type === "revokeSessions"
                            ? `Sign ${confirmAction.user.email} out of all connected Web browsers and Android devices?`
                            : confirmAction?.type === "reset2fa"
                              ? `Remove 2FA protection for ${confirmAction.user.email}?`
                              : confirmAction
                                ? `Mark ${confirmAction.user.email} as email-verified immediately?`
                                : ""
                }
                confirmLabel={
                    confirmAction?.type === "delete"
                        ? "Delete Permanently"
                        : confirmAction?.type === "suspend"
                          ? confirmAction.user.status === "SUSPENDED"
                              ? "Reactivate"
                              : "Suspend Account"
                          : confirmAction?.type === "revokeSessions"
                            ? "Revoke Sessions"
                            : confirmAction?.type === "reset2fa"
                              ? "Disable 2FA"
                              : "Verify Email"
                }
                destructive={
                    confirmAction?.type === "delete" ||
                    (confirmAction?.type === "suspend" &&
                        confirmAction.user.status !== "SUSPENDED")
                }
                loading={loading}
                onConfirm={executeConfirmedAction}
            />
        </div>
    );
}
