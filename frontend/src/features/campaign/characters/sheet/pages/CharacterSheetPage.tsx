import { type FormEvent, useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, Pencil, Replace } from "lucide-react";

import { getErrorMessage } from "../../../../../api/client";
import { usePageTitle } from "../../../../../contexts/PageTitleContext";
import { useCurrentSlug } from "../../../hooks/useCurrentSlug";
import type { Edge } from "../../../live/components/dice/trayCommand";
import { SHOW_ADVANTAGE_KEY, useRollMode, useStoredFlag } from "../../../live/utils/storage";
import { itemPath, livePath } from "../../../utils/campaignPaths";
import ChangeTemplateForm from "../components/ChangeTemplateForm";
import RollButton from "../components/RollButton";
import SheetFieldInput from "../components/SheetFieldInput";
import SheetFieldView from "../components/SheetFieldView";
import SheetRollBar, { type LastRoll } from "../components/SheetRollBar";
import { getSheet, rollFromSheet, updateSheet } from "../services/sheetApi";
import type { SheetResponse, SheetValues } from "../types/sheet";
import { canRollField, damageAfter, hasRolls, type RollTarget } from "../utils/rolls";
import { changedValues, sheetCalculator } from "../utils/sheetMath";

const ROLL_MODES = { everyone: "EVERYONE", gm: "GM", self: "SELF" } as const;
const EDGES = { none: "NONE", adv: "ADVANTAGE", dis: "DISADVANTAGE" } as const;

/**
 * A character's sheet, whatever its template: to read, and for its player and the GMs to edit and,
 * during a live session, to roll from.
 */
export default function CharacterSheetPage() {
    const { campaignId = "", characterId = "" } = useParams();
    // Another character is another page: nothing of the last one stays.
    return <CharacterSheet key={characterId} campaignId={campaignId} characterId={characterId} />;
}

function CharacterSheet({ campaignId, characterId }: { campaignId: string; characterId: string }) {
    const [sheet, setSheet] = useState<SheetResponse | null>(null);
    const [error, setError] = useState("");
    /** The changed fields while editing; null while reading. */
    const [draft, setDraft] = useState<SheetValues | null>(null);
    const [saving, setSaving] = useState(false);
    const [changingTemplate, setChangingTemplate] = useState(false);

    /** Whether a live session is running, to roll into; null until that is known. */
    const [live, setLive] = useState<boolean | null>(null);
    const [edge, setEdge] = useState<Edge>("none");
    const [rollMode, setRollMode] = useRollMode();
    const [wantsAdvantage] = useStoredFlag(SHOW_ADVANTAGE_KEY, true);
    const [rolling, setRolling] = useState(false);
    const [lastRoll, setLastRoll] = useState<LastRoll | null>(null);
    const [rollError, setRollError] = useState("");

    useCurrentSlug(sheet?.campaignName);
    usePageTitle(sheet ? sheet.characterName : undefined);

    useEffect(() => {
        let cancelled = false;

        getSheet(campaignId, characterId)
            .then(data => {
                if (!cancelled) {
                    setSheet(data);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the character sheet."));
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, characterId]);

    const definition = sheet?.template.definition;
    const editing = draft !== null;
    const calculate = useMemo(
        () => (definition && editing ? sheetCalculator(definition) : null),
        [definition, editing]
    );

    if (!sheet || !definition) {
        return (
            <div className="mx-auto w-full max-w-5xl p-6">
                {error
                    ? <p role="alert" className="text-sm text-red-500">{error}</p>
                    : <p className="text-sm text-zinc-500">Loading the character sheet...</p>}
            </div>
        );
    }

    const values = { ...sheet.values, ...draft };
    const changes = changedValues(sheet.values, draft ?? {});
    const changed = Object.keys(changes).length > 0;
    // The public view lacks the fields its numbers come from, so they are the server's while reading.
    const numbers = calculate ? calculate(values) : sheet.computed;

    const rollable = sheet.editable && hasRolls(definition);
    const rollsNow = rollable && live === true && !editing;

    /** The sheet as it is now on the server. A failure leaves the one on the page. */
    function reload() {
        getSheet(campaignId, characterId).then(setSheet).catch(() => undefined);
    }

    async function handleRoll(target: RollTarget, toGm: boolean, critical = false) {
        if (!sheet || !definition) {
            return;
        }
        setRollError("");
        setRolling(true);
        try {
            const result = await rollFromSheet(campaignId, characterId, {
                templateId: sheet.template.id,
                templateVersion: sheet.template.version,
                ...target,
                mode: toGm ? "GM" : ROLL_MODES[rollMode],
                edge: definition.rolls?.advantage ? EDGES[edge] : "NONE",
                critical
            });
            setLastRoll({ result, damage: damageAfter(definition, target, numbers), toGm });
            // As in the dice tray, advantage is for one roll.
            setEdge("none");
        } catch (err) {
            setRollError(getErrorMessage(err, "Could not roll."));
            setLastRoll(null);
            // It may have been changed or released: show how it is now.
            reload();
        } finally {
            setRolling(false);
        }
    }

    async function handleSave(event: FormEvent) {
        event.preventDefault();
        if (!sheet || !changed) {
            setDraft(null);
            return;
        }
        setError("");
        setSaving(true);
        try {
            setSheet(await updateSheet(campaignId, characterId, {
                templateId: sheet.template.id,
                templateVersion: sheet.template.version,
                values: changes
            }));
            setDraft(null);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the character sheet."));
        } finally {
            setSaving(false);
        }
    }

    function handleCancel() {
        if (!changed || window.confirm("Discard your changes to this sheet?")) {
            setDraft(null);
            setError("");
            // Changes made elsewhere weren't followed while editing.
            reload();
        }
    }

    return (
        <form onSubmit={handleSave} className="mx-auto w-full max-w-5xl space-y-5 p-0 sm:p-6">
            <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0">
                    <Link
                        to={itemPath({ id: campaignId, name: sheet.campaignName }, "CHARACTER", characterId)}
                        className="flex items-center gap-1 text-sm text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                    >
                        <ArrowLeft size={14} aria-hidden="true" />
                        {sheet.campaignName}
                    </Link>
                    <h1 className="mt-1 break-words text-3xl font-bold text-zinc-900 dark:text-zinc-100">{sheet.characterName}</h1>
                    <p className="text-sm text-zinc-500">
                        {[sheet.summary, `${sheet.template.name} sheet`].filter(Boolean).join(" · ")}
                    </p>
                </div>
                {sheet.editable && !editing && !changingTemplate && (
                    <div className="flex flex-wrap gap-2">
                        <button
                            type="button"
                            onClick={() => setChangingTemplate(true)}
                            className="flex items-center gap-1 rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                        >
                            <Replace size={16} />
                            Change sheet
                        </button>
                        <button
                            // A new element, not the Save button reused: its click must not submit the form.
                            key="edit"
                            type="button"
                            onClick={() => setDraft({})}
                            className="flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500"
                        >
                            <Pencil size={16} />
                            Edit sheet
                        </button>
                    </div>
                )}
            </div>

            {changingTemplate && (
                <ChangeTemplateForm
                    sheet={sheet}
                    onChanged={changed => {
                        setSheet(changed);
                        setChangingTemplate(false);
                    }}
                    onCancel={() => setChangingTemplate(false)}
                />
            )}

            {sheet.partial && (
                <p className="text-sm text-zinc-500">
                    This is what the party can see. The whole sheet is for its player and the GM.
                </p>
            )}

            {rollable && live === false && !editing && (
                <p className="text-sm text-zinc-500">
                    During a live session this sheet has die buttons that roll into its chat.
                </p>
            )}

            {definition.sections.map(section => (
                <section
                    key={section.key}
                    aria-labelledby={`section-${section.key}`}
                    className="rounded-xl border border-zinc-200 bg-white p-3 shadow-sm sm:p-5 dark:border-zinc-800 dark:bg-zinc-950"
                >
                    <h2 id={`section-${section.key}`} className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                        {section.label}
                    </h2>
                    <div className="mt-3 grid gap-3 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4">
                        {section.fields.map(field => {
                            const wide = field.type === "LONG_TEXT" || field.type === "LIST";
                            return (
                                <div
                                    key={field.key}
                                    className={`min-w-0 rounded-lg bg-zinc-100 px-3 py-2 text-zinc-900 dark:bg-zinc-900 dark:text-zinc-100 ${wide ? "col-span-full" : ""}`}
                                >
                                    <p className="mb-1 break-words text-xs font-medium text-zinc-500">{field.label}</p>
                                    {editing ? (
                                        <SheetFieldInput
                                            definition={definition}
                                            field={field}
                                            value={values[field.key]}
                                            numbers={numbers}
                                            onChange={value => setDraft(current => ({ ...current, [field.key]: value }))}
                                        />
                                    ) : (
                                        <div className="flex items-center justify-between gap-2">
                                            <div className="min-w-0 flex-1">
                                                <SheetFieldView
                                                    definition={definition}
                                                    field={field}
                                                    value={values[field.key]}
                                                    numbers={numbers}
                                                    onRollCell={rollsNow ? (target, toGm) => void handleRoll(target, toGm) : null}
                                                    rolling={rolling}
                                                />
                                            </div>
                                            {rollsNow && canRollField(field, numbers) && (
                                                <RollButton
                                                    label={field.roll?.label ?? field.label}
                                                    disabled={rolling}
                                                    onRoll={toGm => void handleRoll({ field: field.key }, toGm)}
                                                />
                                            )}
                                        </div>
                                    )}
                                </div>
                            );
                        })}
                    </div>
                </section>
            ))}

            {error && <p role="alert" className="text-sm text-red-500">{error}</p>}

            {rollable && (
                <SheetRollBar
                    campaignId={campaignId}
                    livePath={livePath({ id: campaignId, name: sheet.campaignName })}
                    live={live === true}
                    onLiveChange={setLive}
                    onCharactersChanged={() => !editing && reload()}
                    hidden={editing}
                    edge={edge}
                    onEdgeChange={setEdge}
                    showAdvantage={wantsAdvantage && definition.rolls?.advantage !== undefined}
                    mode={rollMode}
                    onModeChange={setRollMode}
                    rolling={rolling}
                    last={lastRoll}
                    hasCriticals={definition.rolls?.critical !== undefined}
                    onRollDamage={critical => lastRoll?.damage && void handleRoll(lastRoll.damage, lastRoll.toGm, critical)}
                    error={rollError}
                />
            )}

            {editing && (
                <div className="sticky bottom-0 flex items-center gap-2 border-t border-zinc-200 bg-zinc-50 py-3 dark:border-zinc-800 dark:bg-zinc-950">
                    <button
                        key="save"
                        type="submit"
                        disabled={saving}
                        className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                    >
                        {saving ? "Saving..." : "Save sheet"}
                    </button>
                    <button
                        type="button"
                        onClick={handleCancel}
                        disabled={saving}
                        className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                    >
                        Cancel
                    </button>
                    {changed && <span className="text-sm text-zinc-500">Unsaved changes</span>}
                </div>
            )}
        </form>
    );
}
