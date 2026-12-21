import { type FormEvent, useState } from "react";
import { Moon, Sun } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { useAuth } from "../../../contexts/AuthContext";
import { useTheme } from "../../../theme/ThemeProvider";
import NotificationSettingsSection from "../../notifications/components/NotificationSettingsSection";
import AccountSection from "../components/AccountSection";
import DevicesSection from "../components/DevicesSection";
import EmailSection from "../components/EmailSection";
import { changePassword, getCurrentUser, updateProfile } from "../services/userService";

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    disabled:cursor-not-allowed disabled:opacity-60
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

const labelText = "text-zinc-600 dark:text-zinc-400";

const panelClass = "rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950";

const buttonClass = "rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50";

/** Must match PasswordPolicy / ChangePasswordRequest on the server. */
const MIN_PASSWORD_LENGTH = 8;

const BROWSER_ZONE = Intl.DateTimeFormat().resolvedOptions().timeZone;

/** All zones the browser knows, and always the two that matter here. */
function zones(saved: string): string[] {
    return [...new Set([...Intl.supportedValuesOf("timeZone"), BROWSER_ZONE, ...(saved ? [saved] : [])])].sort();
}

function ProfileSection() {
    const { user, updateUser } = useAuth();

    const [displayName, setDisplayName] = useState(user?.displayName ?? "");
    // Null until changed here: confirming the email address can fill in the saved one meanwhile.
    const [chosenZone, setChosenZone] = useState<string | null>(null);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [saved, setSaved] = useState(false);

    const savedZone = user?.timeZone ?? "";
    const zone = chosenZone ?? savedZone;
    const trimmed = displayName.trim();
    const unchanged = trimmed === user?.displayName && zone === savedZone;

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSaved(false);
        setSaving(true);

        try {
            updateUser(await updateProfile(trimmed, zone));
            setDisplayName(trimmed);
            setChosenZone(null);
            setSaved(true);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save your profile."));
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Profile</h2>
            <p className="text-sm text-zinc-500">Your display name is what other players see.</p>

            <form onSubmit={handleSubmit} className="mt-4 space-y-3">
                <label className="block text-sm">
                    <span className={labelText}>Username (used to log in; can&apos;t be changed)</span>
                    <input value={user?.username ?? ""} disabled className={inputClass} />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Display name</span>
                    <input
                        value={displayName}
                        required
                        maxLength={100}
                        onChange={e => {
                            setDisplayName(e.target.value);
                            setSaved(false);
                        }}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Time zone (for times in emails; this site always uses your device&apos;s)</span>
                    <select
                        value={zone}
                        onChange={e => {
                            setChosenZone(e.target.value);
                            setSaved(false);
                        }}
                        className={inputClass}
                    >
                        <option value="">Not set (UTC)</option>
                        {zones(savedZone).map(name => (
                            <option key={name} value={name}>
                                {name.replaceAll("_", " ")}{name === BROWSER_ZONE ? " (this device)" : ""}
                            </option>
                        ))}
                    </select>
                </label>

                {error && <p className="text-sm text-red-500">{error}</p>}
                {saved && <p className="text-sm text-emerald-600 dark:text-emerald-400">Profile saved.</p>}

                <button type="submit" disabled={saving || trimmed.length === 0 || unchanged} className={buttonClass}>
                    {saving ? "Saving..." : "Save Profile"}
                </button>
            </form>
        </section>
    );
}

function PasswordSection() {
    const [currentPassword, setCurrentPassword] = useState("");
    const [newPassword, setNewPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [saved, setSaved] = useState(false);

    const tooShort = newPassword.length > 0 && newPassword.length < MIN_PASSWORD_LENGTH;
    const mismatch = confirmPassword.length > 0 && confirmPassword !== newPassword;
    const ready = currentPassword.length > 0
        && newPassword.length >= MIN_PASSWORD_LENGTH
        && confirmPassword === newPassword;

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSaved(false);
        setSaving(true);

        try {
            await changePassword(currentPassword, newPassword);
            setCurrentPassword("");
            setNewPassword("");
            setConfirmPassword("");
            setSaved(true);
        } catch (err) {
            setError(getErrorMessage(err, "Could not change your password."));
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Password</h2>
            <p className="text-sm text-zinc-500">You stay signed in here after changing it; every other device is signed out.</p>

            <form onSubmit={handleSubmit} className="mt-4 space-y-3">
                <label className="block text-sm">
                    <span className={labelText}>Current password</span>
                    <input
                        type="password"
                        autoComplete="current-password"
                        value={currentPassword}
                        onChange={e => setCurrentPassword(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>New password (at least {MIN_PASSWORD_LENGTH} characters)</span>
                    <input
                        type="password"
                        autoComplete="new-password"
                        value={newPassword}
                        maxLength={72}
                        onChange={e => {
                            setNewPassword(e.target.value);
                            setSaved(false);
                        }}
                        className={inputClass}
                    />
                </label>
                {tooShort && (
                    <p className="text-xs text-amber-600 dark:text-amber-400">
                        {MIN_PASSWORD_LENGTH - newPassword.length} more character(s) needed.
                    </p>
                )}

                <label className="block text-sm">
                    <span className={labelText}>Confirm new password</span>
                    <input
                        type="password"
                        autoComplete="new-password"
                        value={confirmPassword}
                        maxLength={72}
                        onChange={e => setConfirmPassword(e.target.value)}
                        className={inputClass}
                    />
                </label>
                {mismatch && <p className="text-xs text-amber-600 dark:text-amber-400">The passwords don&apos;t match.</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}
                {saved && <p className="text-sm text-emerald-600 dark:text-emerald-400">Password changed.</p>}

                <button type="submit" disabled={saving || !ready} className={buttonClass}>
                    {saving ? "Changing..." : "Change Password"}
                </button>
            </form>
        </section>
    );
}

function AppearanceSection() {
    const { theme, toggleTheme } = useTheme();

    const option = (value: "light" | "dark", label: string, Icon: typeof Sun) => (
        <button
            type="button"
            role="radio"
            aria-checked={theme === value}
            onClick={() => theme !== value && toggleTheme()}
            className={`flex items-center gap-2 rounded-md border px-4 py-2 text-sm ${
                theme === value
                    ? "border-indigo-500 bg-indigo-500/10 text-indigo-700 dark:text-indigo-300"
                    : "border-zinc-300 text-zinc-600 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-400 dark:hover:bg-zinc-900"
            }`}
        >
            <Icon size={16} aria-hidden="true" />
            {label}
        </button>
    );

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Appearance</h2>
            <p className="text-sm text-zinc-500">Saved on this device.</p>

            <div role="radiogroup" aria-label="Theme" className="mt-4 flex gap-2">
                {option("light", "Light", Sun)}
                {option("dark", "Dark", Moon)}
            </div>
        </section>
    );
}

export default function Settings() {
    const { updateUser } = useAuth();
    // Loads the notification settings again: they show the address and offer email once it is confirmed.
    const [emailVersion, setEmailVersion] = useState(0);

    return (
        <div className="mx-auto w-full max-w-2xl space-y-6 p-6">
            <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">Settings</h1>
            <ProfileSection />
            <EmailSection
                panelClass={panelClass}
                inputClass={inputClass}
                buttonClass={buttonClass}
                onConfirmed={() => {
                    setEmailVersion(version => version + 1);
                    getCurrentUser().then(updateUser).catch(error => console.warn("Could not load the profile again", error));
                }}
            />
            <NotificationSettingsSection key={emailVersion} panelClass={panelClass} />
            <PasswordSection />
            <DevicesSection panelClass={panelClass} />
            <AppearanceSection />
            <AccountSection panelClass={panelClass} inputClass={inputClass} />
        </div>
    );
}
