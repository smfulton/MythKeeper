import { isAxiosError } from "axios";
import { useState } from "react";

import { getErrorMessage } from "../../../../../api/client";
import { updateSheet } from "../services/sheetApi";
import type { SheetResponse } from "../types/sheet";
import { fitImport, fromDndBeyondPdf, type ImportGroup, importedValues, type SheetImport } from "../utils/dndBeyondPdf";
import { readPdfFields } from "../utils/pdfFields";

interface Props {
    sheet: SheetResponse;
    onImported: (sheet: SheetResponse) => void;
    onCancel: () => void;
}

/** Reads a character sheet PDF (as D&D Beyond exports it) in the browser and fills this sheet from it. */
export default function PdfImportForm({ sheet, onImported, onCancel }: Props) {
    const [found, setFound] = useState<SheetImport | null>(null);
    const [groups, setGroups] = useState<ImportGroup[]>([]);
    const [taken, setTaken] = useState<Set<string>>(new Set());
    const [reading, setReading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");

    async function handleFile(file: File | undefined) {
        setError("");
        setFound(null);
        setGroups([]);
        if (!file) {
            return;
        }
        setReading(true);
        try {
            const read = fromDndBeyondPdf(await readPdfFields(await file.arrayBuffer()));
            if (!read) {
                setError("This PDF has no character sheet boxes to read. A scanned or printed sheet can't be imported: use a fillable one, such as D&D Beyond's export.");
                return;
            }
            const fitting = fitImport(read, sheet.template.definition);
            if (!fitting.some(group => group.id === "abilities")) {
                setError(`The ${sheet.template.name} sheet has no ability scores to put these in. Change this character to the 5th Edition sheet first.`);
                return;
            }
            setFound(read);
            setGroups(fitting);
            setTaken(new Set(fitting.map(group => group.id)));
        } catch {
            setError("Could not read this PDF.");
        } finally {
            setReading(false);
        }
    }

    async function handleImport() {
        const { values, shown } = importedValues(sheet.values, groups.filter(group => taken.has(group.id)));
        setError("");
        setSaving(true);
        try {
            onImported(await updateSheet(sheet.campaignId, sheet.characterId, {
                templateId: sheet.template.id,
                templateVersion: sheet.template.version,
                values,
                shown
            }));
        } catch (err) {
            setError(isAxiosError(err) && err.response?.status === 409
                ? "Someone changed this sheet while you were importing. Close this and import again."
                : getErrorMessage(err, "Could not import the sheet."));
            setSaving(false);
        }
    }

    const toggle = (id: string) => setTaken(current => {
        const next = new Set(current);
        if (!next.delete(id)) {
            next.add(id);
        }
        return next;
    });

    return (
        <section
            aria-label="Import from PDF"
            className="space-y-3 rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950"
        >
            <label className="block text-sm">
                <span className="text-zinc-600 dark:text-zinc-400">A character sheet PDF for {sheet.characterName}</span>
                <input
                    type="file"
                    accept="application/pdf,.pdf"
                    disabled={reading || saving}
                    onChange={e => handleFile(e.target.files?.[0])}
                    className="mt-1 block w-full text-sm text-zinc-700 file:mr-3 file:rounded-md file:border-0 file:bg-zinc-100 file:px-3 file:py-2 file:text-sm file:text-zinc-700 hover:file:bg-zinc-200 dark:text-zinc-300 dark:file:bg-zinc-800 dark:file:text-zinc-200"
                />
            </label>
            {!found && (
                <p className="text-sm text-zinc-500">
                    The official fillable sheet, as D&amp;D Beyond exports it (Character → Export to PDF). The file is read on
                    this device and isn&apos;t uploaded; you pick what to take before anything changes.
                </p>
            )}
            {reading && <p className="text-sm text-zinc-500">Reading…</p>}
            {found && (
                <>
                    {found.name && found.name !== sheet.characterName && (
                        <p className="text-sm text-amber-600 dark:text-amber-400">This PDF is for {found.name}.</p>
                    )}
                    <ul className="space-y-2">
                        {groups.map(group => (
                            <li key={group.id}>
                                <label className="flex items-start gap-2 text-sm">
                                    <input
                                        type="checkbox"
                                        checked={taken.has(group.id)}
                                        onChange={() => toggle(group.id)}
                                        disabled={saving}
                                        className="mt-0.5"
                                    />
                                    <span className="min-w-0">
                                        <span className="font-medium text-zinc-800 dark:text-zinc-200">{group.label}</span>
                                        {group.summary && <span className="block break-words text-zinc-500">{group.summary}</span>}
                                    </span>
                                </label>
                            </li>
                        ))}
                    </ul>
                    <p className="text-sm text-zinc-500">
                        What you take replaces what the sheet has there, lists included. Current hit points, spell slots and
                        hit dice stay as they are.
                    </p>
                </>
            )}
            {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
            <div className="flex gap-2">
                <button
                    type="button"
                    onClick={handleImport}
                    disabled={!found || taken.size === 0 || saving}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {saving ? "Importing..." : "Import"}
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
