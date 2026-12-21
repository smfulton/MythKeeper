import { useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Upload } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { campaignPath } from "../../utils/campaignPaths";
import { importCampaign } from "../services/backupApi";
import { MAX_FILE_BYTES, parseBackup } from "../utils/backup";

/** Pick an exported campaign file; it becomes a new campaign of mine and opens. */
export default function ImportCampaignButton() {
    const navigate = useNavigate();
    const input = useRef<HTMLInputElement>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function load(file: File) {
        setError("");
        if (file.size > MAX_FILE_BYTES) {
            setError("This file is too large to be a campaign file.");
            return;
        }
        const parsed = parseBackup(await file.text());
        if ("error" in parsed) {
            setError(parsed.error);
            return;
        }
        const name = parsed.backup.campaign?.name ?? "this campaign";
        if (!window.confirm(`Make a new campaign "${name}" from this file? You will own it; its characters are nobody's until claimed.`)) {
            return;
        }
        setBusy(true);
        try {
            navigate(campaignPath(await importCampaign(parsed.backup)));
        } catch (err) {
            setError(getErrorMessage(err, "Could not import it."));
            setBusy(false);
        }
    }

    return (
        <div className="flex flex-col items-end gap-1">
            <button
                type="button"
                disabled={busy}
                onClick={() => input.current?.click()}
                className="flex items-center gap-2 rounded-lg border border-zinc-300 px-4 py-2 text-sm font-medium text-zinc-800 hover:bg-zinc-200 disabled:opacity-50 dark:border-zinc-700 dark:text-zinc-200 dark:hover:bg-zinc-800"
            >
                <Upload size={16} /> {busy ? "Importing…" : "Import"}
            </button>
            <input
                ref={input}
                type="file"
                accept=".json,application/json"
                className="hidden"
                aria-label="Campaign file to import"
                onChange={event => {
                    const file = event.target.files?.[0];
                    event.target.value = "";
                    if (file) {
                        load(file);
                    }
                }}
            />
            {error && <p role="alert" className="max-w-xs text-right text-sm text-red-600 dark:text-red-400">{error}</p>}
        </div>
    );
}
