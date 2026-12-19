import { useEffect, useState } from "react";

import { getErrorMessage } from "../../../../../api/client";
import { changeSheetTemplate, getSheetTemplates } from "../services/sheetApi";
import type { SheetResponse, SheetTemplateOption } from "../types/sheet";

interface Props {
    sheet: SheetResponse;
    onChanged: (sheet: SheetResponse) => void;
    onCancel: () => void;
}

/** Gives the character another template, e.g. 5th Edition instead of Basic. */
export default function ChangeTemplateForm({ sheet, onChanged, onCancel }: Props) {
    const { campaignId, characterId, template } = sheet;
    const [others, setOthers] = useState<SheetTemplateOption[] | null>(null);
    const [chosen, setChosen] = useState("");
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        getSheetTemplates(campaignId)
            .then(templates => {
                if (!cancelled) {
                    const list = templates.filter(other => other.id !== template.id);
                    setOthers(list);
                    setChosen(list[0]?.id ?? "");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the kinds of sheet."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, template.id]);

    async function handleChange() {
        setError("");
        setSaving(true);
        try {
            onChanged(await changeSheetTemplate(campaignId, characterId, chosen));
        } catch (err) {
            setError(getErrorMessage(err, "Could not change the sheet."));
            setSaving(false);
        }
    }

    return (
        <section
            aria-label="Change sheet"
            className="space-y-3 rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950"
        >
            <label className="block text-sm">
                <span className="text-zinc-600 dark:text-zinc-400">New sheet for {sheet.characterName}</span>
                <select
                    value={chosen}
                    disabled={!others || saving}
                    onChange={e => setChosen(e.target.value)}
                    className="mt-1 block w-full max-w-sm rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                >
                    {others?.map(other => <option key={other.id} value={other.id}>{other.name}</option>)}
                </select>
            </label>
            <p className="text-sm text-zinc-500">
                Race, class, level and description are on every sheet. Anything else filled in on the {template.name} sheet
                is hidden, not deleted: it comes back if you change to that sheet again.
            </p>
            {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
            <div className="flex gap-2">
                <button
                    type="button"
                    onClick={handleChange}
                    disabled={!chosen || saving}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {saving ? "Changing..." : "Change sheet"}
                </button>
                <button
                    type="button"
                    onClick={onCancel}
                    disabled={saving}
                    className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                    Cancel
                </button>
            </div>
        </section>
    );
}
