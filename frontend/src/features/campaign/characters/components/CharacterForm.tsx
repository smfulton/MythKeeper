import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import CreatureSizeSelect from "../../components/CreatureSizeSelect";
import type { CampaignMemberResponse } from "../../types/campaign";
import type { CreatureSize } from "../../types/creatureSize";
import type { SheetTemplateOption } from "../sheet/types/sheet";
import { fromDndBeyondPdf, type SheetImport } from "../sheet/utils/dndBeyondPdf";
import { readPdfFields } from "../sheet/utils/pdfFields";
import { CREATURE_SIZES } from "../../types/creatureSize";
import type {
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../types/character";

interface Props {
    /** Pass a character to edit it; omit to create a new one. */
    initial?: PlayerCharacterResponse;
    /** GM creating: lets them pick who plays it. */
    members?: CampaignMemberResponse[];
    /** Creating: the kinds of sheet to choose from, the default one first. */
    templates?: SheetTemplateOption[];
    /** Creating from a PDF: what to fill the new character's sheet with. */
    onSubmit: (request: PlayerCharacterRequest, pdf?: SheetImport) => Promise<void>;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

export default function CharacterForm({ initial, members, templates, onSubmit, onCancel }: Props) {

    const [name, setName] = useState(initial?.name ?? "");
    const [race, setRace] = useState(initial?.race ?? "");
    const [className, setClassName] = useState(initial?.className ?? "");
    const [level, setLevel] = useState(initial?.level ?? 1);
    const [creatureSize, setCreatureSize] = useState<CreatureSize>(initial?.creatureSize ?? "MEDIUM");
    const [description, setDescription] = useState(initial?.description ?? "");
    const [ownerUsername, setOwnerUsername] = useState("");
    const [sheetTemplateId, setSheetTemplateId] = useState("");
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");
    const [pdf, setPdf] = useState<SheetImport | null>(null);

    /** Fills the form from a character sheet PDF; its sheet is filled once the character is made. */
    async function handlePdf(file: File | undefined) {
        setError("");
        setPdf(null);
        if (!file) {
            return;
        }
        try {
            const found = fromDndBeyondPdf(await readPdfFields(await file.arrayBuffer()));
            if (!found) {
                setError("This PDF has no character sheet boxes to read. Use a fillable one, such as D&D Beyond's export.");
                return;
            }
            const values = Object.assign({}, ...found.groups.map(group => group.values));
            setName(found.name?.slice(0, 100) ?? name);
            setRace(typeof values.race === "string" ? values.race.slice(0, 100) : race);
            setClassName(typeof values.class === "string" ? values.class.slice(0, 100) : className);
            setLevel(typeof values.level === "number" ? Math.min(values.level, 30) : level);
            const size = CREATURE_SIZES.find(option => option.label.toLowerCase() === found.size?.toLowerCase());
            if (size) {
                setCreatureSize(size.value);
            }
            // Its values are the 5th Edition sheet's.
            const fifth = templates?.find(template => /5th edition|5e/i.test(template.name));
            if (fifth) {
                setSheetTemplateId(fifth.id);
            }
            setPdf(found);
        } catch {
            setError("Could not read this PDF.");
        }
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onSubmit({
                name: name.trim(),
                race,
                className,
                level,
                creatureSize,
                description,
                ...(members && { ownerUsername: ownerUsername || null }),
                ...(sheetTemplateId && { sheetTemplateId })
            }, pdf ?? undefined);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the character."));
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            {!initial && (
                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">
                        Fill from a character sheet PDF (optional, such as D&amp;D Beyond&apos;s export; read on this device)
                    </span>
                    <input
                        type="file"
                        accept="application/pdf,.pdf"
                        disabled={submitting}
                        onChange={e => handlePdf(e.target.files?.[0])}
                        className="mt-1 block w-full text-sm text-zinc-700 file:mr-3 file:rounded-md file:border-0 file:bg-zinc-200 file:px-3 file:py-2 file:text-sm file:text-zinc-700 hover:file:bg-zinc-300 dark:text-zinc-300 dark:file:bg-zinc-800 dark:file:text-zinc-200"
                    />
                    {pdf && (
                        <span className="mt-1 block text-zinc-500">
                            Its scores, skills, attacks, spells, features, items and story go on the sheet once you add the character.
                        </span>
                    )}
                </label>
            )}

            <div className="grid gap-3 sm:grid-cols-2">
                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Name</span>
                    <input
                        value={name}
                        required
                        maxLength={100}
                        onChange={e => setName(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Level</span>
                    <input
                        type="number"
                        min={1}
                        max={30}
                        required
                        value={level}
                        onChange={e => setLevel(Number(e.target.value))}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Race / Ancestry</span>
                    <input
                        value={race}
                        maxLength={100}
                        onChange={e => setRace(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Class</span>
                    <input
                        value={className}
                        maxLength={100}
                        onChange={e => setClassName(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Size (new tokens start with it)</span>
                    <CreatureSizeSelect value={creatureSize} onChange={setCreatureSize} className={inputClass} />
                </label>

                {templates && (
                    <label className="block text-sm">
                        <span className="text-zinc-600 dark:text-zinc-400">Character sheet (can be changed later)</span>
                        <select
                            value={sheetTemplateId || templates[0]?.id}
                            onChange={e => setSheetTemplateId(e.target.value)}
                            className={inputClass}
                        >
                            {templates.map(template => (
                                <option key={template.id} value={template.id}>{template.name}</option>
                            ))}
                        </select>
                    </label>
                )}
            </div>

            {members && (
                <label className="block text-sm">
                    <span className="text-zinc-600 dark:text-zinc-400">Played by</span>
                    <select
                        value={ownerUsername}
                        onChange={e => setOwnerUsername(e.target.value)}
                        className={inputClass}
                    >
                        <option value="">Nobody yet: players can claim it</option>
                        {members.map(member => (
                            <option key={member.username} value={member.username}>{member.displayName}</option>
                        ))}
                    </select>
                </label>
            )}

            <label className="block text-sm">
                <span className="text-zinc-600 dark:text-zinc-400">Description</span>
                <textarea
                    rows={3}
                    value={description}
                    onChange={e => setDescription(e.target.value)}
                    className={inputClass}
                />
            </label>

            {error && <p className="text-sm text-red-500">{error}</p>}

            <div className="flex gap-2">
                <button
                    type="submit"
                    disabled={submitting || name.trim().length === 0}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {submitting ? "Saving..." : initial ? "Save Character" : "Create Character"}
                </button>

                <button
                    type="button"
                    onClick={onCancel}
                    className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                    Cancel
                </button>
            </div>
        </form>
    );
}
