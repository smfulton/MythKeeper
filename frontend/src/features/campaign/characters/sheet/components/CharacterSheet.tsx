import { type FormEvent, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { isAxiosError } from "axios";
import { Link } from "react-router-dom";
import { ArrowLeft, BedDouble, FileUp, Pencil, Replace } from "lucide-react";

import { getErrorMessage } from "../../../../../api/client";
import type { Edge } from "../../../live/components/dice/trayCommand";
import { SHOW_ADVANTAGE_KEY, useRollMode, useStoredFlag } from "../../../live/utils/storage";
import { itemPath, livePath } from "../../../utils/campaignPaths";
import ChangeTemplateForm from "./ChangeTemplateForm";
import PdfImportForm from "./PdfImportForm";
import FieldRoll from "./FieldRoll";
import RestForm from "./RestForm";
import SheetFieldInput from "./SheetFieldInput";
import SheetFieldView from "./SheetFieldView";
import SheetRollBar, { type LastRoll } from "./SheetRollBar";
import { getSheet, playSheet, rollFromSheet, updateSheet } from "../services/sheetApi";
import type { SheetPlayAction, SheetResponse, SheetValues } from "../types/sheet";
import { damageAfter, hasRolls, type RollTarget } from "../utils/rolls";
import { changedValues, rebaseDraft, sheetCalculator } from "../utils/sheetMath";

const ROLL_MODES = { everyone: "EVERYONE", gm: "GM", self: "SELF" } as const;
const EDGES = { none: "NONE", adv: "ADVANTAGE", dis: "DISADVANTAGE" } as const;

interface Props {
    campaignId: string;
    characterId: string;
    /** Its names, once they are known and when they change. */
    onNames?: (names: { characterName: string; campaignName: string }) => void;
    /** Beside the map: narrow, without a heading, and the live page follows the session for it. */
    panel?: {
        live: boolean;
        /** Goes up when a character of the campaign changed. */
        version: number;
        /** Whether there are edits that closing it would lose. */
        onUnsaved: (unsaved: boolean) => void;
    };
}

/**
 * A character's sheet, whatever its template: to read, and for its player and the GMs to edit, to
 * count on during play and, during a live session, to roll from. Give it a key per character.
 */
export default function CharacterSheet({ campaignId, characterId, onNames, panel }: Props) {
    const [sheet, setSheet] = useState<SheetResponse | null>(null);
    const [error, setError] = useState("");
    /** The changed fields while editing; null while reading. */
    const [draft, setDraft] = useState<SheetValues | null>(null);
    const [saving, setSaving] = useState(false);
    const [changingTemplate, setChangingTemplate] = useState(false);
    const [importing, setImporting] = useState(false);

    /** Whether a live session is running, to roll into; null until that is known. */
    const [pageLive, setLive] = useState<boolean | null>(null);
    const live = panel ? panel.live : pageLive;
    const [edge, setEdge] = useState<Edge>("none");
    const [rollMode, setRollMode] = useRollMode();
    const [wantsAdvantage] = useStoredFlag(SHOW_ADVANTAGE_KEY, true);
    /** A roll or a change during play is on its way. */
    const [busy, setBusy] = useState(false);
    const [lastRoll, setLastRoll] = useState<LastRoll | null>(null);
    /** Why the last roll or change didn't happen. */
    const [playError, setPlayError] = useState("");
    /** The key of the rest that is being looked at. */
    const [resting, setResting] = useState<string | null>(null);
    /** The last reload, and whether its answer is still to come. */
    const reloading = useRef({ number: 0, waiting: false });

    const characterName = sheet?.characterName;
    const campaignName = sheet?.campaignName;
    useEffect(() => {
        if (characterName !== undefined && campaignName !== undefined) {
            onNames?.({ characterName, campaignName });
        }
    }, [characterName, campaignName, onNames]);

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

    /** The sheet as it is now on the server. A failure leaves the one on screen. */
    const reload = useCallback(() => {
        const number = ++reloading.current.number;
        reloading.current.waiting = true;
        getSheet(campaignId, characterId)
            .then(data => number === reloading.current.number && setSheet(data))
            .catch(() => undefined)
            .finally(() => {
                if (number === reloading.current.number) {
                    reloading.current.waiting = false;
                }
            });
    }, [campaignId, characterId]);

    // While editing nothing is followed; saving compares with what was changed meanwhile.
    const version = panel?.version ?? 0;
    const seenVersion = useRef(version);
    useEffect(() => {
        if (seenVersion.current !== version) {
            seenVersion.current = version;
            if (!editing) {
                reload();
            }
        }
    }, [version, editing, reload]);

    const unsaved = !!sheet && Object.keys(changedValues(sheet.values, draft ?? {})).length > 0;
    const onUnsaved = panel?.onUnsaved;
    useEffect(() => {
        onUnsaved?.(unsaved);
        return () => onUnsaved?.(false);
    }, [unsaved, onUnsaved]);

    const calculate = useMemo(
        () => (definition && editing ? sheetCalculator(definition) : null),
        [definition, editing]
    );

    if (!sheet || !definition) {
        return (
            <div className={panel ? "" : "mx-auto w-full max-w-5xl p-0 sm:p-6"}>
                {error
                    ? <p role="alert" className="text-sm text-red-500">{error}</p>
                    : <p className="text-sm text-zinc-500">Loading the character sheet...</p>}
            </div>
        );
    }

    const values = { ...sheet.values, ...draft };
    const changes = changedValues(sheet.values, draft ?? {});
    const changed = unsaved;
    // The public view lacks the fields its numbers come from, so they are the server's while reading.
    const numbers = calculate ? calculate(values) : sheet.computed;

    const rollable = sheet.editable && hasRolls(definition);
    const playing = sheet.editable && !editing;
    const rest = playing ? definition.rests?.find(({ key }) => key === resting) : undefined;

    /** Shows the answer to a change. A reload that is under way may be older than it: ask again. */
    function show(changed: SheetResponse) {
        setSheet(changed);
        if (reloading.current.waiting) {
            reload();
        }
    }

    async function handlePlay(action: SheetPlayAction): Promise<boolean> {
        if (!sheet) {
            return false;
        }
        setPlayError("");
        setBusy(true);
        try {
            show(await playSheet(sheet, action));
            return true;
        } catch (err) {
            setPlayError(getErrorMessage(err, "Could not change the sheet."));
            reload();
            return false;
        } finally {
            setBusy(false);
        }
    }

    async function handleRoll(target: RollTarget, toGm: boolean, critical = false) {
        if (!sheet || !definition) {
            return;
        }
        setPlayError("");
        setBusy(true);
        try {
            const result = await rollFromSheet(campaignId, characterId, {
                templateId: sheet.template.id,
                templateVersion: sheet.template.version,
                ...target,
                mode: toGm ? "GM" : ROLL_MODES[rollMode],
                edge: definition.rolls?.advantage ? EDGES[edge] : "NONE",
                critical
            });
            if (result.sheet) {
                show(result.sheet);
            }
            setLastRoll({ result, damage: damageAfter(definition, target, numbers), toGm });
            // As in the dice tray, advantage is for one roll.
            setEdge("none");
        } catch (err) {
            setPlayError(getErrorMessage(err, "Could not roll."));
            setLastRoll(null);
            // It may have been changed or released: show how it is now.
            reload();
        } finally {
            setBusy(false);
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
                values: changes,
                shown: Object.fromEntries(Object.keys(changes).map(key => [key, sheet.values[key] ?? null]))
            }));
            setDraft(null);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the character sheet."));
            if (isAxiosError(err) && err.response?.status === 409) {
                await followWhileEditing(sheet);
            }
        } finally {
            setSaving(false);
        }
    }

    /** Puts the draft on top of what someone else saved meanwhile, so that saving again is a choice. */
    async function followWhileEditing(loaded: SheetResponse) {
        const newer = await getSheet(campaignId, characterId).catch(() => null);
        if (newer && newer.template.id === loaded.template.id && newer.template.version === loaded.template.version) {
            setDraft(current => current && rebaseDraft(current, loaded.values, newer.values));
            setSheet(newer);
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

    const small = panel ? "btn-sm" : "";

    return (
        <form onSubmit={handleSave} className={`@container w-full ${panel ? "space-y-3" : "mx-auto max-w-5xl space-y-5 p-0 sm:p-6"}`}>
            <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0">
                    {!panel && <Link
                        to={itemPath({ id: campaignId, name: sheet.campaignName }, "CHARACTER", characterId)}
                        className="flex items-center gap-1 text-sm text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                    >
                        <ArrowLeft size={14} aria-hidden="true" />
                        {sheet.campaignName}
                    </Link>}
                    {!panel && <h1 className="mt-1 break-words text-3xl font-bold text-zinc-900 dark:text-zinc-100">{sheet.characterName}</h1>}
                    <p className="mt-1 text-sm text-zinc-500">
                        {[sheet.summary, `${sheet.template.name} sheet`].filter(Boolean).join(" · ")}
                    </p>
                </div>
                {sheet.editable && !editing && !changingTemplate && !importing && (
                    <div className="flex flex-wrap gap-2">
                        {definition.rests?.map(({ key, label }) => (
                            <button
                                key={key}
                                type="button"
                                aria-expanded={rest?.key === key}
                                onClick={() => setResting(rest?.key === key ? null : key)}
                                className={`btn btn-secondary ${small}`}
                            >
                                <BedDouble size={16} />
                                {label}
                            </button>
                        ))}
                        {/* Rare enough for the sheet's own page. */}
                        {!panel && <>
                            <button
                                type="button"
                                onClick={() => {
                                    setResting(null);
                                    setImporting(true);
                                }}
                                title="Fill this sheet from a character sheet PDF, such as D&D Beyond's"
                                className="btn btn-secondary"
                            >
                                <FileUp size={16} />
                                Import PDF
                            </button>
                            <button
                                type="button"
                                onClick={() => {
                                    setResting(null);
                                    setChangingTemplate(true);
                                }}
                                className="btn btn-secondary"
                            >
                                <Replace size={16} />
                                Change sheet
                            </button>
                        </>}
                        <button
                            // A new element, not the Save button reused: its click must not submit the form.
                            key="edit"
                            type="button"
                            onClick={() => {
                                setResting(null);
                                setPlayError("");
                                setDraft({});
                            }}
                            className={`btn btn-primary ${small}`}
                        >
                            <Pencil size={16} />
                            Edit sheet
                        </button>
                    </div>
                )}
            </div>

            {importing && (
                <PdfImportForm
                    sheet={sheet}
                    onImported={imported => {
                        show(imported);
                        setImporting(false);
                    }}
                    onCancel={() => setImporting(false)}
                />
            )}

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

            {rest && (
                <RestForm
                    key={rest.key}
                    sheet={sheet}
                    rest={rest}
                    onRested={rested => {
                        show(rested);
                        setResting(null);
                    }}
                    onCancel={() => setResting(null)}
                >
                    {definition.sections.flatMap(section => section.fields)
                        .filter(field => rest.rolls?.includes(field.key))
                        .map(field => (
                            <div key={field.key} className="flex flex-wrap items-center gap-3 text-sm">
                                <span className="text-zinc-500">{field.label}</span>
                                <SheetFieldView
                                    definition={definition}
                                    field={field}
                                    value={values[field.key]}
                                    numbers={numbers}
                                    onRollCell={null}
                                    onPlay={null}
                                    busy={busy}
                                />
                                <FieldRoll
                                    definition={definition}
                                    field={field}
                                    values={values}
                                    numbers={numbers}
                                    live={live === true}
                                    busy={busy}
                                    onRoll={(target, toGm) => void handleRoll(target, toGm)}
                                />
                            </div>
                        ))}
                </RestForm>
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

            {panel && (
                <nav
                    aria-label="Parts of the sheet"
                    className="sticky -top-3 z-10 -mx-3 flex gap-1 overflow-x-auto [scrollbar-width:thin] border-b border-zinc-200 bg-zinc-50 px-3 py-2 dark:border-zinc-800 dark:bg-zinc-950"
                >
                    {definition.sections.map(section => (
                        <button
                            key={section.key}
                            type="button"
                            onClick={() => document.getElementById(`section-${section.key}`)?.scrollIntoView({ block: "start" })}
                            className="btn btn-xs btn-secondary shrink-0"
                        >
                            {section.label}
                        </button>
                    ))}
                </nav>
            )}

            {definition.sections.map(section => (
                <section
                    key={section.key}
                    aria-labelledby={`section-${section.key}`}
                    className="card p-3 @2xl:p-5"
                >
                    <h2 id={`section-${section.key}`} className={`text-lg font-semibold text-zinc-900 dark:text-zinc-100 ${panel ? "scroll-mt-14" : ""}`}>
                        {section.label}
                    </h2>
                    <div className="mt-3 grid grid-cols-2 gap-2 @2xl:grid-cols-3 @2xl:gap-3 @4xl:grid-cols-4">
                        {section.fields.map(field => {
                            const wide = field.type === "LONG_TEXT" || field.type === "LIST";
                            return (
                                <div
                                    key={field.key}
                                    className={`min-w-0 rounded-lg bg-zinc-100 px-3 py-2 text-zinc-900 dark:bg-zinc-900 dark:text-zinc-100 ${wide ? "col-span-full" : field.amounts ? "col-span-2" : editing && field.type === "SKILL" ? "@max-lg:col-span-2" : ""}`}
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
                                        <div className="flex flex-wrap items-center justify-between gap-2">
                                            {/* The buttons of a resource don't shrink: its dice go below them instead. */}
                                            <div className={`flex-1 ${field.type === "RESOURCE" ? "min-w-fit" : "min-w-0"}`}>
                                                <SheetFieldView
                                                    definition={definition}
                                                    field={field}
                                                    value={values[field.key]}
                                                    numbers={numbers}
                                                    onRollCell={playing && live ? (target, toGm) => void handleRoll(target, toGm) : null}
                                                    onPlay={playing ? handlePlay : null}
                                                    busy={busy}
                                                />
                                            </div>
                                            {playing && (
                                                <FieldRoll
                                                    definition={definition}
                                                    field={field}
                                                    values={values}
                                                    numbers={numbers}
                                                    live={live === true}
                                                    busy={busy}
                                                    onRoll={(target, toGm) => void handleRoll(target, toGm)}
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

            {/* Also for those who only read: their sheet follows what changes during play. */}
            <SheetRollBar
                campaignId={campaignId}
                inPanel={!!panel}
                livePath={livePath({ id: campaignId, name: sheet.campaignName })}
                live={live === true}
                onLiveChange={setLive}
                onCharactersChanged={() => !editing && reload()}
                hidden={editing}
                rollable={rollable}
                edge={edge}
                onEdgeChange={setEdge}
                showAdvantage={wantsAdvantage && definition.rolls?.advantage !== undefined}
                mode={rollMode}
                onModeChange={setRollMode}
                busy={busy}
                last={lastRoll}
                hasCriticals={definition.rolls?.critical !== undefined}
                onRollDamage={critical => lastRoll?.damage && void handleRoll(lastRoll.damage, lastRoll.toGm, critical)}
                error={playError}
            />

            {editing && (
                <div className={`sticky ${panel ? "-bottom-3" : "-bottom-6"} z-10 flex items-center gap-2 border-t border-zinc-200 bg-zinc-50 py-3 dark:border-zinc-800 dark:bg-zinc-950`}>
                    <button
                        key="save"
                        type="submit"
                        disabled={saving}
                        className="btn btn-primary"
                    >
                        {saving ? "Saving..." : "Save sheet"}
                    </button>
                    <button
                        type="button"
                        onClick={handleCancel}
                        disabled={saving}
                        className="btn btn-secondary"
                    >
                        Cancel
                    </button>
                    {changed && <span className="text-sm text-zinc-500">Unsaved changes</span>}
                </div>
            )}
        </form>
    );
}
