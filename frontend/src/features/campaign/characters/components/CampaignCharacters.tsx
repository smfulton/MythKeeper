import { useEffect, useState } from "react";
import { Plus, SlidersHorizontal } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { getCampaignMembers } from "../../services/campaignService";
import type { CampaignMemberResponse } from "../../types/campaign";
import CharacterCard from "./CharacterCard";
import CharacterForm from "./CharacterForm";
import { importIntoSheet } from "../sheet/services/pdfImport";
import type { SheetImport } from "../sheet/utils/dndBeyondPdf";
import CharacterGmControls from "./CharacterGmControls";
import CharacterSettingsForm from "./CharacterSettingsForm";
import {
    answerClaim,
    assignCharacter,
    claimCharacter,
    createCharacter,
    deleteCharacter,
    getCharacters,
    getCharacterSettings,
    releaseCharacter,
    reserveCharacter,
    updateCharacter,
    updateCharacterSettings
} from "../services/characterApi";
import type {
    CharacterSettings,
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../types/character";
import { getSheetTemplates } from "../sheet/services/sheetApi";
import type { SheetTemplateOption } from "../sheet/types/sheet";
import { groupCharacters } from "../utils/groupCharacters";

interface Props {
    campaignId: string;
    canManage: boolean;
    myUsername: string;
    /** Changes when members change: a member who leaves gives up their characters. */
    refreshKey?: number;
}

/**
 * The Characters panel inside a campaign workspace: the ones I play, the ones waiting to be
 * claimed, and the rest of the party. GMs also assign, reserve and set the claiming rules.
 */
export default function CampaignCharacters({ campaignId, canManage, myUsername, refreshKey = 0 }: Props) {

    const [characters, setCharacters] = useState<PlayerCharacterResponse[]>([]);
    const [settings, setSettings] = useState<CharacterSettings | null>(null);
    const [members, setMembers] = useState<CampaignMemberResponse[]>([]);
    const [templates, setTemplates] = useState<SheetTemplateOption[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [busyId, setBusyId] = useState<string | null>(null);
    const [open, setOpen] = useState<"create" | "settings" | null>(null);
    const [editingId, setEditingId] = useState<string | null>(null);

    // Bumping this re-runs the fetch effect after a change.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        Promise.all([
            getCharacters(campaignId),
            getCharacterSettings(campaignId),
            canManage ? getCampaignMembers(campaignId) : [],
            getSheetTemplates(campaignId)
        ])
            .then(([characterList, settingsData, memberList, templateList]) => {
                if (!cancelled) {
                    setCharacters(characterList);
                    setSettings(settingsData);
                    setMembers(memberList);
                    setTemplates(templateList);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load characters."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, canManage, reloadKey, refreshKey]);

    async function handleCreate(request: PlayerCharacterRequest, pdf?: SheetImport) {
        const created = await createCharacter(campaignId, request);
        setOpen(null);
        if (pdf) {
            try {
                await importIntoSheet(campaignId, created.id, pdf);
            } catch (err) {
                setError(getErrorMessage(err, `${created.name} was added, but the PDF couldn't fill the sheet: open it and use Import PDF.`));
            }
        }
        load();
    }

    async function handleUpdate(characterId: string, request: PlayerCharacterRequest) {
        await updateCharacter(campaignId, characterId, request);
        setEditingId(null);
        load();
    }

    async function handleSettings(changed: CharacterSettings) {
        await updateCharacterSettings(campaignId, changed);
        setOpen(null);
        load();
    }

    /** Runs a change to one character, then loads the list again (also after a failure: it was out of date). */
    async function run(character: PlayerCharacterResponse, action: () => Promise<unknown>, fallback: string) {
        setBusyId(character.id);
        setError("");
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, fallback));
        } finally {
            setBusyId(null);
            load();
        }
    }

    function handleClaim(character: PlayerCharacterResponse) {
        const waits = settings?.claimsNeedApproval && character.reservedForUsername !== myUsername;
        if (window.confirm(waits ? `Ask the GM to play ${character.name}?` : `Play ${character.name} in this campaign?`)) {
            run(character, () => claimCharacter(campaignId, character.id), "Could not claim the character.");
        }
    }

    function handleRelease(character: PlayerCharacterResponse) {
        const question = character.requestedByUsername === myUsername
            ? `Withdraw your claim on ${character.name}?`
            : `Release ${character.name}? Any changes are kept, and another player can claim it.`;
        if (window.confirm(question)) {
            run(character, () => releaseCharacter(campaignId, character.id), "Could not release the character.");
        }
    }

    function handleDelete(character: PlayerCharacterResponse) {
        if (window.confirm(`Delete ${character.name}? This cannot be undone.`)) {
            run(character, () => deleteCharacter(campaignId, character.id), "Could not delete the character.");
        }
    }

    const groups = groupCharacters(characters, myUsername);
    const atLimit = settings !== null && groups.mine.length >= settings.maxPerPlayer;
    const canCreate = canManage || (settings?.playersCreate === true && !atLimit);

    /** Why a player sees no Claim buttons, when that isn't obvious. */
    function claimHint(): string {
        if (canManage || groups.available.length === 0) {
            return "";
        }
        if (settings?.claimsLocked) {
            return "The GM has locked claims for now.";
        }
        if (atLimit) {
            return groups.mine.length === 1
                ? "You already have a character here. Release it to claim another."
                : "You have as many characters as the GM allows.";
        }
        return "";
    }

    function section(title: string, list: PlayerCharacterResponse[], hint = "") {
        if (list.length === 0) {
            return null;
        }
        return (
            <section>
                <h3 className="text-sm font-medium text-zinc-700 dark:text-zinc-300">
                    {title} <span className="text-zinc-500">{list.length}</span>
                </h3>
                {hint && <p className="text-sm text-zinc-500">{hint}</p>}
                <div className="mt-2 grid items-start gap-3 xl:grid-cols-2">
                    {list.map(character =>
                        editingId === character.id ? (
                            <div key={character.id} className="xl:col-span-2">
                                <CharacterForm
                                    initial={character}
                                    onSubmit={request => handleUpdate(character.id, request)}
                                    onCancel={() => setEditingId(null)}
                                />
                            </div>
                        ) : (
                            <CharacterCard
                                key={character.id}
                                character={character}
                                busy={busyId === character.id}
                                onEdit={() => {
                                    setEditingId(character.id);
                                    setOpen(null);
                                }}
                                onChanged={load}
                                onDelete={() => handleDelete(character)}
                                onRelease={() => handleRelease(character)}
                                onClaim={() => handleClaim(character)}
                            >
                                {canManage && (
                                    <CharacterGmControls
                                        character={character}
                                        members={members}
                                        busy={busyId === character.id}
                                        onAssign={username => run(character,
                                            () => assignCharacter(campaignId, character.id, username),
                                            "Could not assign the character.")}
                                        onReserve={username => run(character,
                                            () => reserveCharacter(campaignId, character.id, username),
                                            "Could not reserve the character.")}
                                        onAnswer={approve => run(character,
                                            () => answerClaim(campaignId, character.id, approve),
                                            "Could not answer the claim.")}
                                    />
                                )}
                            </CharacterCard>
                        )
                    )}
                </div>
            </section>
        );
    }

    return (
        <div id="characters" className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">

            <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                        Characters
                    </h2>
                    <p className="text-sm text-zinc-500">
                        {characters.length} character{characters.length !== 1 && "s"}
                    </p>
                </div>

                <div className="flex gap-2">
                    {canManage && settings && (
                        <button
                            onClick={() => setOpen(open === "settings" ? null : "settings")}
                            aria-expanded={open === "settings"}
                            className="flex items-center gap-1 rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                        >
                            <SlidersHorizontal size={16} />
                            Claim Settings
                        </button>
                    )}
                    {canCreate && open !== "create" && (
                        <button
                            onClick={() => {
                                setOpen("create");
                                setEditingId(null);
                            }}
                            className="flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500"
                        >
                            <Plus size={16} />
                            Add Character
                        </button>
                    )}
                </div>
            </div>

            <div className="mt-4 space-y-5">

                {open === "settings" && settings && (
                    <CharacterSettingsForm
                        initial={settings}
                        onSubmit={handleSettings}
                        onCancel={() => setOpen(null)}
                    />
                )}

                {open === "create" && (
                    <CharacterForm
                        members={canManage ? members : undefined}
                        templates={templates}
                        onSubmit={handleCreate}
                        onCancel={() => setOpen(null)}
                    />
                )}

                {loading && <p className="text-sm text-zinc-500">Loading characters...</p>}

                {error && <p role="alert" className="text-sm text-red-500">{error}</p>}

                {!loading && !error && characters.length === 0 && open !== "create" && (
                    <p className="text-sm text-zinc-500">
                        {canManage
                            ? "No characters yet. Add the party's characters for your players to claim."
                            : canCreate
                                ? "No characters yet. Add the first adventurer to this campaign."
                                : "No characters yet. The GM adds them for you to claim."}
                    </p>
                )}

                {section("Mine", groups.mine)}
                {section(canManage ? "Unclaimed" : "Available to claim", groups.available, claimHint())}
                {section("Party", groups.party)}
            </div>
        </div>
    );
}
