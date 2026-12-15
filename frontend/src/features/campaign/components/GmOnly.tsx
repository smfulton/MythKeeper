import { Lock } from "lucide-react";

/** Amber "GM only" pill for content hidden from players. */
export function GmOnlyBadge() {
    return (
        <span className="flex items-center gap-1 rounded-full bg-amber-500/15 px-2 py-0.5 text-xs font-medium text-amber-700 dark:text-amber-400">
            <Lock size={12} />
            GM only
        </span>
    );
}

/** Boxed GM notes. The server only sends notes to the OWNER and DMs. */
export function GmNotes({ notes }: { notes: string }) {
    return (
        <div className="mt-3 rounded-md border border-amber-500/30 bg-amber-500/5 p-3">
            <p className="flex items-center gap-1 text-xs font-medium text-amber-700 dark:text-amber-400">
                <Lock size={12} />
                GM notes
            </p>
            <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300">
                {notes}
            </p>
        </div>
    );
}
