/** The token from "#token=…": in the fragment, it never reaches a server log or another site. */
export function tokenFromHash(hash: string): string | null {
    const token = new URLSearchParams(hash.replace(/^#/, "")).get("token");
    return token && /^[A-Za-z0-9_-]{20,100}$/.test(token) ? token : null;
}

/** Why the new password can't be used yet, or null. */
export function newPasswordProblem(password: string, again: string): string | null {
    if (password.length < 8) {
        return "Use at least 8 characters.";
    }
    if (password !== again) {
        return "The two passwords are not the same.";
    }
    return null;
}
