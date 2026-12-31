import { useMemo, useState, type ReactNode } from "react";
import { BedDouble, ChevronDown, ChevronRight, ChevronsLeft, ChevronsRight, Eye, EyeOff, Lock, LockOpen, MapPinPlus, Pencil, Plus, Search, Shield, Skull, Trash2, Ungroup, User, Users } from "lucide-react";

import MemberControls, { MemberNumbers } from "../../../characters/sheet/components/MemberControls";
import PartyRest from "../../../characters/sheet/components/PartyRest";
import type { PartyMember } from "../../../characters/sheet/types/party";
import type { SheetPlayAction } from "../../../characters/sheet/types/sheet";
import { conditionText, partyRests } from "../../../characters/sheet/utils/party";
import type { PlayerCharacterResponse } from "../../../characters/types/character";
import { GROUP_COLORS, TOKEN_COLORS, TOKEN_DRAG_TYPE, type GroupColor, type MapTokenResponse, type TokenDragData, type TokenKind, type UpdateTokenGroupRequest, type UpdateTokenRequest } from "../../../maps/tokens/token";
import type { NpcResponse } from "../../../npcs/types/npc";
import CreatureSizeSelect from "../../../components/CreatureSizeSelect";
import type { CreatureSize } from "../../../types/creatureSize";
import { tokenPicture } from "../../../pictures/pictureApi";
import { stored, useStoredFlag } from "../../utils/storage";
import { aliveCount, enemiesLike, enemyEntries, groupHp, matchesNpc, matchesSearch, sortEnemies, type EnemySort } from "../../utils/tabletop";
import TokenEditor from "./TokenEditor";

/** Saves a picture for a token, or takes it away with null; an enemy's also for the others given. */
type PictureChange = (token: MapTokenResponse, image: Blob | null, others: MapTokenResponse[]) => Promise<unknown>;

interface Props {
    campaignId: string;
    characters: PlayerCharacterResponse[];
    /** What the sheets say of the characters this user may change. */
    party: PartyMember[];
    /** A change of a sheet is on its way. */
    playing: boolean;
    /** Changes a character's sheet; tells whether it worked. */
    onPlay: (member: PartyMember, action: SheetPlayAction) => Promise<boolean>;
    /** Opens a character's sheet beside the map. */
    onOpenSheet: (characterId: string) => void;
    npcs: NpcResponse[];
    /** Tokens on the map on screen; null when no map is shown. */
    tokens: MapTokenResponse[] | null;
    isGm: boolean;
    myUsername?: string;
    collapsed: boolean;
    onCollapsedChange: (collapsed: boolean) => void;
    selected: Set<string>;
    /** The initiative section, shown above the groups. */
    initiative?: ReactNode;
    /** Select a token, centre the map on it and flash it. */
    onPick: (tokenId: string) => void;
    /** GM: place a character or NPC in the middle of the screen. */
    onPlace: (data: TokenDragData) => void;
    onAddEnemies: (enemies: EnemyAdd) => Promise<string | null>;
    /** GM: renames a group, or hides or locks all of it. */
    onGroupChange: (groupId: string, request: UpdateTokenGroupRequest) => void;
    onUngroup: (groupId: string) => void;
    /** Selects these tokens on the map. */
    onSelectMany: (tokenIds: string[]) => void;
    /** GM: takes these off the map (Ctrl+Z puts them back). */
    onRemoveMany: (tokenIds: string[]) => void;
    /** The tokens of the row under the mouse, to point them out on the map; [] when none. */
    onHover: (tokenIds: string[]) => void;
    onUpdate: (tokenId: string, request: UpdateTokenRequest) => void;
    onPicture: PictureChange;
    onRemove: (tokenId: string) => void;
}

interface GroupProps {
    id: string;
    title: string;
    icon: ReactNode;
    count: number | string;
    tone: string;
    children: ReactNode;
}

interface EnemyGroupProps {
    id: string;
    name: string;
    tokens: MapTokenResponse[];
    /** All its tokens are selected. */
    selected: boolean;
    onSelect: () => void;
    onChange: (request: UpdateTokenGroupRequest) => void;
    onUngroup: () => void;
    /** Takes all its tokens off the map. */
    onRemove: () => void;
    onHover: (tokenIds: string[]) => void;
    children: ReactNode;
}

const SORT_KEY = "mk.live.enemySort";
const ENEMY_SORTS: [EnemySort, string][] = [["number", "By number"], ["name", "By name"], ["hp", "Lowest HP"], ["initiative", "Initiative"]];

export interface EnemyAdd {
    name: string;
    count: number;
    maxHp: number | null;
    /** "2d8+2": rolled for each, in place of maxHp. */
    hpDice: string | null;
    /** What players see, or null for the name. */
    playerName: string | null;
    hidden: boolean;
    size: CreatureSize;
}

const iconButton = "rounded p-0.5 text-zinc-400 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100";

/**
 * The GM's group of enemies as one row: how many are still up, their HP added up, and an eye and a lock
 * for all of them. Clicking it selects them all on the map. Opens to list them; open or closed is remembered.
 */
function EnemyGroup({ id, name, tokens, selected, onSelect, onChange, onUngroup, onRemove, onHover, children }: EnemyGroupProps) {
    const [open, setOpen] = useStoredFlag(`mk.live.enemyGroup.${id}`, false);
    const [renaming, setRenaming] = useState<string | null>(null);
    const [settings, setSettings] = useState(false);
    const color = tokens[0]?.groupColor ?? null;
    const shownAs = tokens[0]?.playerName?.replace(/\s+\d+$/, "") ?? "";
    const alive = aliveCount(tokens);
    const hp = groupHp(tokens);
    const allHidden = tokens.every(token => token.hidden);
    const allLocked = tokens.every(token => token.locked);

    function saveName() {
        const wanted = renaming?.trim();
        setRenaming(null);
        if (wanted && wanted !== name) {
            onChange({ name: wanted });
        }
    }

    return (
        <li>
            <div
                onClick={onSelect}
                onMouseEnter={() => onHover(tokens.map(token => token.id))}
                onMouseLeave={() => onHover([])}
                title="Select them all on the map"
                className={`flex cursor-pointer items-center gap-1.5 rounded px-2 py-1.5 text-sm
                    ${selected ? "bg-indigo-50 ring-1 ring-indigo-300 dark:bg-indigo-950/50 dark:ring-indigo-800" : "hover:bg-zinc-100 dark:hover:bg-zinc-900"}`}
            >
                <button
                    type="button"
                    onClick={event => { event.stopPropagation(); setOpen(value => !value); }}
                    aria-expanded={open}
                    aria-label={open ? `Close the group ${name}` : `Open the group ${name}`}
                    className={iconButton}
                >
                    {open ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                </button>
                {color && <span className="size-2.5 shrink-0 rounded-full" style={{ background: GROUP_COLORS[color] }} aria-hidden />}
                <div className="min-w-0 flex-1">
                    {renaming != null ? (
                        <input
                            autoFocus
                            aria-label="Group name"
                            value={renaming}
                            maxLength={100}
                            onClick={event => event.stopPropagation()}
                            onChange={event => setRenaming(event.target.value)}
                            onBlur={saveName}
                            onKeyDown={event => {
                                if (event.key === "Enter") {
                                    saveName();
                                } else if (event.key === "Escape") {
                                    setRenaming(null);
                                }
                                event.stopPropagation();
                            }}
                            className="w-full rounded border border-zinc-300 bg-white px-1 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                        />
                    ) : (
                        <p className="truncate text-zinc-900 dark:text-zinc-100" title={name}>
                            {name} <span className={alive === 0 ? "text-zinc-400" : "text-zinc-500"} title={`${alive} of ${tokens.length} still up`}>({alive}/{tokens.length})</span>
                        </p>
                    )}
                    {hp && (
                        <div className="mt-0.5 h-1 overflow-hidden rounded bg-zinc-200 dark:bg-zinc-800" title={`${hp.hp}/${hp.maxHp} HP in all`}>
                            <div className="h-full bg-red-600" style={{ width: `${Math.round(100 * hp.hp / Math.max(1, hp.maxHp))}%` }} />
                        </div>
                    )}
                </div>
                <div className="flex shrink-0">
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); onChange({ hidden: !allHidden }); }}
                        aria-pressed={allHidden}
                        aria-label={allHidden ? `Show the group ${name} to players` : `Hide the group ${name} from players`}
                        title={allHidden ? "Hidden from players: show them all" : "Hide them all from players"}
                        className={iconButton}
                    >
                        {allHidden ? <EyeOff size={14} /> : <Eye size={14} />}
                    </button>
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); onChange({ locked: !allLocked }); }}
                        aria-pressed={allLocked}
                        aria-label={allLocked ? `Unlock the group ${name}` : `Lock the group ${name}`}
                        title={allLocked ? "Locked: unlock them all" : "Lock them all"}
                        className={iconButton}
                    >
                        {allLocked ? <Lock size={14} /> : <LockOpen size={14} />}
                    </button>
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); setSettings(value => !value); }}
                        aria-expanded={settings}
                        aria-label={`Change the group ${name}`}
                        title="Name, colour, what players see"
                        className={iconButton}
                    >
                        <Pencil size={14} />
                    </button>
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); onUngroup(); }}
                        aria-label={`Ungroup ${name}`}
                        title="Ungroup: the tokens stay ( Ctrl+Shift+G )"
                        className={iconButton}
                    >
                        <Ungroup size={14} />
                    </button>
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); onRemove(); }}
                        aria-label={`Delete the group ${name} and its tokens`}
                        title="Delete them all from the map (Ctrl+Z puts them back)"
                        className={iconButton}
                    >
                        <Trash2 size={14} />
                    </button>
                </div>
            </div>
            {settings && (
                <div className="mx-2 mb-1 space-y-1.5 rounded-md border border-zinc-200 bg-zinc-50 p-2 text-xs dark:border-zinc-800 dark:bg-zinc-900">
                    <button type="button" onClick={() => setRenaming(name)} className="flex items-center gap-1 text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100">
                        <Pencil size={12} /> Rename the group
                    </button>
                    <form
                        onSubmit={event => {
                            event.preventDefault();
                            const value = new FormData(event.currentTarget).get("playerName")?.toString().trim() ?? "";
                            onChange({ playerName: value });
                        }}
                        className="flex items-center gap-1"
                    >
                        <label className="flex min-w-0 flex-1 items-center gap-1 text-zinc-500" title="Players see this name, numbered, in place of yours. Empty: yours">
                            Players see
                            <input
                                key={shownAs}
                                name="playerName"
                                defaultValue={shownAs}
                                maxLength={96}
                                placeholder={name}
                                className="min-w-0 flex-1 rounded border border-zinc-300 bg-white px-1 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                            />
                        </label>
                        <button type="submit" className="rounded border border-zinc-300 px-1.5 py-0.5 hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800">Save</button>
                    </form>
                    <div className="flex flex-wrap items-center gap-1" role="radiogroup" aria-label="Colour on the map">
                        <span className="text-zinc-500">Colour</span>
                        {(Object.keys(GROUP_COLORS) as GroupColor[]).map(key => (
                            <button
                                key={key}
                                type="button"
                                role="radio"
                                aria-checked={color === key}
                                aria-label={key}
                                title={key}
                                onClick={() => onChange({ color: key })}
                                className={`size-4 rounded-full ${color === key ? "ring-2 ring-zinc-900 ring-offset-1 dark:ring-zinc-100" : ""}`}
                                style={{ background: GROUP_COLORS[key] }}
                            />
                        ))}
                        <button type="button" role="radio" aria-checked={color == null} onClick={() => onChange({ color: "" })} className="rounded px-1 text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                            none
                        </button>
                    </div>
                </div>
            )}
            {open && <ul className="ml-3 space-y-0.5 border-l border-zinc-200 pl-1 dark:border-zinc-800">{children}</ul>}
        </li>
    );
}

/** A collapsible group (Players, NPCs, Enemies); open or closed is remembered per user. */
function Group({ id, title, icon, count, tone, children }: GroupProps) {
    const [open, setOpen] = useStoredFlag(`mk.live.group.${id}`, true);
    return (
        <section>
            <button
                type="button"
                onClick={() => setOpen(value => !value)}
                aria-expanded={open}
                className="flex w-full items-center gap-1.5 rounded px-2 py-1.5 text-left text-xs font-semibold uppercase tracking-wide text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-900"
            >
                {open ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                <span className={tone}>{icon}</span>
                {title}
                <span className="ml-auto font-normal normal-case tracking-normal">{count}</span>
            </button>
            {open && <ul className="mb-2 space-y-0.5">{children}</ul>}
        </section>
    );
}

function Code({ token, kind }: { token?: MapTokenResponse; kind: TokenKind }) {
    if (!token) {
        return <span className="w-8 shrink-0 text-center text-xs text-zinc-400" aria-hidden>—</span>;
    }
    const colors = TOKEN_COLORS[kind];
    return (
        <span
            className="flex h-6 w-8 shrink-0 items-center justify-center rounded-full text-[11px] font-bold"
            style={{ background: token.health === "DOWN" ? "#52525b" : colors.fill, color: colors.text, opacity: token.hidden ? 0.6 : 1 }}
        >
            {token.code}
        </span>
    );
}

function Status({ token, isGm, hpElsewhere }: { token?: MapTokenResponse; isGm: boolean; hpElsewhere: boolean }) {
    if (!token) {
        return null;
    }
    return (
        <span className="flex shrink-0 items-center gap-1 text-[11px] text-zinc-500">
            {token.hidden && <EyeOff size={12} aria-label="Hidden from players" />}
            {token.locked && <Lock size={12} aria-label="Locked" />}
            {hpElsewhere ? null : token.hp != null && token.maxHp != null && (isGm || token.kind === "PC") ? (
                <span className={token.health === "DOWN" ? "text-zinc-400 line-through" : token.health === "BLOODIED" ? "text-red-600" : ""}>
                    {token.hp}/{token.maxHp}
                </span>
            ) : token.health ? (
                <span className={token.health === "DOWN" ? "text-zinc-400" : "text-red-600"}>
                    {token.health === "DOWN" ? "down" : "bloodied"}
                </span>
            ) : null}
        </span>
    );
}

interface RowProps {
    campaignId: string;
    kind: TokenKind;
    name: string;
    detail?: string | null;
    token?: MapTokenResponse;
    /** Enemies: the others of the same name. */
    alike?: MapTokenResponse[];
    /** A character this user may change: what its sheet says, and the controls for it. */
    member?: PartyMember;
    sheet?: ReactNode;
    /** Opens or closes the controls of a character without a token here. */
    onToggle?: () => void;
    badge?: ReactNode;
    isGm: boolean;
    isOwn: boolean;
    selected: boolean;
    /** GM, with a map on screen and this one not on it yet. */
    placeable?: TokenDragData;
    onPick: (tokenId: string) => void;
    onPlace: (data: TokenDragData) => void;
    onUpdate: (tokenId: string, request: UpdateTokenRequest) => void;
    onPicture: PictureChange;
    onRemove: (tokenId: string) => void;
    onHover?: (tokenIds: string[]) => void;
}

function Row({ campaignId, kind, name, detail, token, alike = [], member, sheet, onToggle, badge, isGm, isOwn, selected, placeable, onPick, onPlace, onUpdate, onPicture, onRemove, onHover }: RowProps) {
    const { conditions: onSheet } = member ?? {};
    const conditions = onSheet ? onSheet.rows.map(row => conditionText(onSheet, row)) : token?.conditions ?? [];
    return (
        <li>
            <div
                draggable={!!placeable}
                onDragStart={event => {
                    if (placeable) {
                        event.dataTransfer.setData(TOKEN_DRAG_TYPE, JSON.stringify(placeable));
                        event.dataTransfer.effectAllowed = "copy";
                    }
                }}
                onClick={() => token ? onPick(token.id) : onToggle?.()}
                onMouseEnter={() => token && onHover?.([token.id])}
                onMouseLeave={() => token && onHover?.([])}
                className={`flex items-center gap-2 rounded px-2 py-1.5 text-sm
                    ${token || onToggle ? "cursor-pointer" : ""} ${placeable ? "cursor-grab" : ""}
                    ${selected ? "bg-indigo-50 ring-1 ring-indigo-300 dark:bg-indigo-950/50 dark:ring-indigo-800" : "hover:bg-zinc-100 dark:hover:bg-zinc-900"}`}
                title={placeable ? "Drag onto the map, or press Place" : token ? "Show on the map" : undefined}
            >
                <Code token={token} kind={kind} />
                <div className="min-w-0 flex-1">
                    {member ? (
                        // Its click is the row's.
                        <button type="button" aria-expanded={selected} className="block max-w-full truncate text-left text-zinc-900 dark:text-zinc-100" title={name}>{name}</button>
                    ) : (
                        <p className="truncate text-zinc-900 dark:text-zinc-100" title={name}>{name}</p>
                    )}
                    {(detail || conditions.length > 0) && (
                        <p className="truncate text-xs text-zinc-500" title={[detail, ...conditions].filter(Boolean).join(" · ")}>
                            {conditions.length > 0 && !member ? conditions.join(", ") : detail}
                        </p>
                    )}
                    {member && <MemberNumbers member={member} />}
                    {member && conditions.length > 0 && (
                        <p className="break-words text-xs text-amber-700 dark:text-amber-400">{conditions.join(", ")}</p>
                    )}
                </div>
                <Status token={token} isGm={isGm} hpElsewhere={!!member?.hp} />
                {badge}
                {placeable && (
                    <button
                        type="button"
                        onClick={event => { event.stopPropagation(); onPlace(placeable); }}
                        aria-label={`Place ${name} on the map`}
                        title="Place in the middle of the screen"
                        className="rounded p-0.5 text-zinc-400 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                    >
                        <MapPinPlus size={15} />
                    </button>
                )}
            </div>
            {selected && token && (isGm || isOwn || conditions.length > 0) && (
                <TokenEditor
                    // Fresh HP fields whenever the token changes; those of a sheet follow it by themselves.
                    key={member?.hp ? token.id : `${token.id}-${token.version}`}
                    token={token}
                    sheet={sheet}
                    sheetKeeps={{ hp: !!member?.hp, conditions: !!onSheet }}
                    isGm={isGm}
                    isOwn={isOwn}
                    picture={tokenPicture(campaignId, token)}
                    alike={alike}
                    onUpdate={request => onUpdate(token.id, request)}
                    onPicture={(image, others) => onPicture(token, image, others)}
                    onRemove={() => onRemove(token.id)}
                />
            )}
            {selected && !token && sheet && (
                <div className="mx-2 mb-2 rounded-md border border-zinc-200 bg-zinc-50 p-2 dark:border-zinc-800 dark:bg-zinc-900">{sheet}</div>
            )}
        </li>
    );
}

function FindField({ value, onChange, placeholder, label }: { value: string; onChange: (value: string) => void; placeholder: string; label: string }) {
    return (
        <label className="flex min-w-0 flex-1 items-center gap-1 rounded border border-zinc-300 bg-white px-1.5 dark:border-zinc-700 dark:bg-zinc-900">
            <Search size={12} className="shrink-0 text-zinc-400" aria-hidden />
            <input
                value={value}
                onChange={event => onChange(event.target.value)}
                onKeyDown={event => event.key === "Escape" && onChange("")}
                placeholder={placeholder}
                aria-label={label}
                className="min-w-0 flex-1 bg-transparent py-0.5 text-xs text-zinc-900 outline-none dark:text-zinc-100"
            />
        </label>
    );
}

function Empty({ children }: { children: ReactNode }) {
    return <li className="px-2 py-1 text-xs text-zinc-500">{children}</li>;
}

/** GM: add enemies by name and count ("Goblin" × 3 → E1 Goblin 1, E2 Goblin 2, E3 Goblin 3). */
function AddEnemyForm({ onAdd }: { onAdd: Props["onAddEnemies"] }) {
    const [open, setOpen] = useState(false);
    const [name, setName] = useState("");
    const [count, setCount] = useState("1");
    const [maxHp, setMaxHp] = useState("");
    const [playerName, setPlayerName] = useState("");
    const [hidden, setHidden] = useState(false);
    const [size, setSize] = useState<CreatureSize>("MEDIUM");
    const [error, setError] = useState("");
    const [busy, setBusy] = useState(false);

    if (!open) {
        return (
            <li>
                <button
                    type="button"
                    onClick={() => setOpen(true)}
                    className="flex w-full items-center gap-1 rounded px-2 py-1 text-xs text-indigo-600 hover:bg-zinc-100 dark:text-indigo-400 dark:hover:bg-zinc-900"
                >
                    <Plus size={13} /> Add enemies
                </button>
            </li>
        );
    }

    const input = "field field-sm text-xs";

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        setBusy(true);
        const hp = maxHp.trim();
        const dice = /d/i.test(hp);
        const problem = await onAdd({
            name, count: Number(count) || 1, maxHp: hp === "" || dice ? null : Number(hp), hpDice: dice ? hp : null,
            playerName: playerName.trim() || null, hidden, size
        });
        setBusy(false);
        if (problem) {
            setError(problem);
        } else {
            setName("");
            setError("");
        }
    }

    return (
        <li>
            <form onSubmit={submit} className="mx-2 space-y-1.5 rounded-md border border-zinc-200 bg-zinc-50 p-2 dark:border-zinc-800 dark:bg-zinc-900">
                <input value={name} onChange={e => setName(e.target.value)} placeholder="Goblin" maxLength={95} aria-label="Enemy name" className={`${input} w-full`} autoFocus />
                <div className="flex items-center gap-1 text-xs text-zinc-500">
                    ×<input value={count} onChange={e => setCount(e.target.value)} inputMode="numeric" aria-label="How many (up to 50)" title="Up to 50; more than one makes a group" className={`${input} w-10`} />
                    HP<input value={maxHp} onChange={e => setMaxHp(e.target.value)} placeholder="7 or 2d6" aria-label="Max HP, or dice to roll for each" title="A number, or dice like 2d6 rolled for each" className={`${input} w-16`} />
                </div>
                <input
                    value={playerName}
                    onChange={e => setPlayerName(e.target.value)}
                    placeholder="Players see (optional)"
                    maxLength={95}
                    aria-label="Name players see"
                    title="Players see this name, numbered, in place of yours"
                    className={`${input} w-full`}
                />
                <div className="flex items-center gap-2 text-xs text-zinc-500">
                    <label className="flex items-center gap-1">
                        Size <CreatureSizeSelect value={size} onChange={setSize} className={input} />
                    </label>
                    <label className="flex items-center gap-1" title="Players don't see hidden tokens">
                        <input type="checkbox" checked={hidden} onChange={e => setHidden(e.target.checked)} /> hidden
                    </label>
                </div>
                {error && <p className="text-xs text-red-500">{error}</p>}
                <div className="flex justify-end gap-1">
                    <button type="button" onClick={() => setOpen(false)} className="rounded px-2 py-0.5 text-xs text-zinc-500 hover:bg-zinc-200 dark:hover:bg-zinc-800">Done</button>
                    <button type="submit" disabled={!name.trim() || busy} className="rounded bg-indigo-600 px-2 py-0.5 text-xs text-white hover:bg-indigo-500 disabled:opacity-50">
                        Add
                    </button>
                </div>
            </form>
        </li>
    );
}

/**
 * The left side of the tabletop: the party, NPCs and enemies, with their token codes on the
 * map on screen. Clicking a row finds its token; the GM drags rows onto the map (or presses
 * Place) and edits the selected token here. NPCs are those on the map; the search finds the others. Characters show what their sheets say, for the GM all
 * of them and for a player their own, also without a token. Collapses to a thin strip.
 */
export default function TablePanel(props: Props) {
    const { campaignId, characters, party, playing, onPlay, onOpenSheet, npcs, tokens, isGm, myUsername, collapsed, onCollapsedChange, selected, initiative, onPick, onPlace, onAddEnemies, onUpdate, onPicture, onRemove, onGroupChange, onUngroup, onSelectMany, onRemoveMany, onHover } = props;
    /** The character without a token whose controls are open. */
    const [openId, setOpenId] = useState<string | null>(null);
    const rests = useMemo(() => partyRests(party), [party]);
    const [restLabel, setRestLabel] = useState<string | null>(null);
    const rest = isGm ? rests.find(({ label }) => label === restLabel) : undefined;
    const [search, setSearch] = useState("");
    const [npcSearch, setNpcSearch] = useState("");
    const [sort, setSort] = useState<EnemySort>(() => stored<EnemySort>(SORT_KEY, "number", ENEMY_SORTS.map(([value]) => value)));

    if (collapsed) {
        return (
            <div className="flex h-full w-10 flex-col items-center gap-3 border-r border-zinc-200 bg-white py-2 dark:border-zinc-800 dark:bg-zinc-950">
                <button
                    type="button"
                    onClick={() => onCollapsedChange(false)}
                    aria-label="Show the party panel ( [ )"
                    title="Show the party panel ( [ )"
                    className="rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 dark:hover:bg-zinc-900 dark:hover:text-zinc-100"
                >
                    <ChevronsRight size={18} />
                </button>
                <Users size={16} className="text-sky-500" aria-hidden />
                <Shield size={16} className="text-amber-500" aria-hidden />
                <Skull size={16} className="text-red-500" aria-hidden />
            </div>
        );
    }

    const onMap = tokens ?? [];
    const byCharacter = new Map(onMap.filter(t => t.characterId != null).map(t => [t.characterId!, t]));
    const memberOf = new Map(party.map(member => [member.characterId, member]));
    const byNpc = new Map(onMap.filter(t => t.npcId != null).map(t => [t.npcId!, t]));
    const enemies = onMap.filter(t => t.kind === "ENEMY");
    // Players also see NPC tokens of NPCs they don't have in their list (a GM-only NPC revealed on the map).
    const npcIds = new Set(npcs.map(npc => npc.id));
    const extraNpcTokens = onMap.filter(t => t.kind === "NPC" && t.npcId != null && !npcIds.has(t.npcId));
    const activeNpcs = npcs.filter(npc => byNpc.has(npc.id));
    const npcCount = npcs.length + extraNpcTokens.length;
    const activeCount = activeNpcs.length + extraNpcTokens.length;
    const findingNpc = npcSearch.trim() !== "";
    // Those on the map come first.
    const shownNpcs = findingNpc
        ? [...activeNpcs, ...npcs.filter(npc => !byNpc.has(npc.id))].filter(npc => matchesNpc(npc, byNpc.get(npc.id), npcSearch))
        : activeNpcs;
    const shownExtras = findingNpc ? extraNpcTokens.filter(token => matchesSearch(token, npcSearch)) : extraNpcTokens;
    const canPlace = isGm && tokens != null;
    const npcDetail = (npc: NpcResponse) => [npc.title, npc.locationName].filter(Boolean).join(" · ") || null;
    const shared = { campaignId, isGm, onPick, onPlace, onUpdate, onPicture, onRemove, onHover };
    const fallen = enemies.filter(token => token.health === "DOWN");
    const sortedEnemies = sortEnemies(enemies, sort);
    const found = search.trim() ? sortedEnemies.filter(token => matchesSearch(token, search)) : null;

    return (
        <aside
            aria-label="Party, NPCs and enemies"
            className="flex h-full w-72 flex-col border-r border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-950"
        >
            <div className="flex items-center justify-between border-b border-zinc-200 px-3 py-2 dark:border-zinc-800">
                <span className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">At the table</span>
                <button
                    type="button"
                    onClick={() => onCollapsedChange(true)}
                    aria-label="Hide the party panel ( [ )"
                    title="Hide the party panel ( [ )"
                    className="rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 dark:hover:bg-zinc-900 dark:hover:text-zinc-100"
                >
                    <ChevronsLeft size={18} />
                </button>
            </div>

            <div className="min-h-0 flex-1 overflow-y-auto p-2">
                {initiative}
                <Group id="players" title="Party" icon={<Users size={14} />} count={characters.length} tone="text-sky-500">
                    {characters.length === 0 && <Empty>No characters in this campaign yet.</Empty>}
                    {isGm && rests.length > 0 && (
                        <li className="flex flex-wrap gap-1 px-2 pb-1">
                            {rests.map(({ label }) => (
                                <button
                                    key={label}
                                    type="button"
                                    aria-expanded={rest?.label === label}
                                    title={`${label} for the party`}
                                    onClick={() => setRestLabel(current => current === label ? null : label)}
                                    className="flex items-center gap-1 rounded border border-zinc-300 px-1.5 py-0.5 text-xs text-zinc-600 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-400 dark:hover:bg-zinc-800"
                                >
                                    <BedDouble size={12} /> {label}
                                </button>
                            ))}
                        </li>
                    )}
                    {rest && <li><PartyRest key={rest.label} choice={rest} onClose={() => setRestLabel(null)} /></li>}
                    {characters.map(character => {
                        const token = byCharacter.get(character.id);
                        const member = memberOf.get(character.id);
                        const isOwn = character.ownerUsername === myUsername;
                        return (
                            <Row
                                key={character.id}
                                {...shared}
                                kind="PC"
                                name={character.name}
                                detail={[character.ownerDisplayName ?? "Unclaimed", character.summary].filter(Boolean).join(" · ")}
                                token={token}
                                member={member}
                                sheet={member && (
                                    <MemberControls
                                        member={member}
                                        busy={playing}
                                        onPlay={action => onPlay(member, action)}
                                        onOpenSheet={() => onOpenSheet(character.id)}
                                    />
                                )}
                                onToggle={member && (() => setOpenId(current => current === character.id ? null : character.id))}
                                isOwn={isOwn}
                                selected={token ? selected.has(token.id) : openId === character.id}
                                placeable={canPlace && !token ? { kind: "PC", characterId: character.id } : undefined}
                                badge={isOwn
                                    ? <span title="Your character"><User size={14} className="text-sky-500" aria-label="Your character" /></span>
                                    : undefined}
                            />
                        );
                    })}
                </Group>

                <Group id="npcs" title="NPCs" icon={<Shield size={14} />} count={activeCount === npcCount ? npcCount : `${activeCount} of ${npcCount} on the map`} tone="text-amber-500">
                    {npcCount === 0 && <Empty>{isGm ? "No NPCs yet." : "No NPCs have been shared yet."}</Empty>}
                    {npcCount > 0 && (
                        <li className="flex px-2 pb-1">
                            <FindField value={npcSearch} onChange={setNpcSearch} placeholder="Find any NPC (name, place)" label="Find an NPC" />
                        </li>
                    )}
                    {npcCount > 0 && shownNpcs.length + shownExtras.length === 0 && (
                        <Empty>{findingNpc ? "No NPC matches." : canPlace ? "None on this map. Search to find and place one." : "None on the map. Search to find one."}</Empty>
                    )}
                    {shownNpcs.map(npc => {
                        const token = byNpc.get(npc.id);
                        return (
                            <Row
                                key={npc.id}
                                {...shared}
                                kind="NPC"
                                name={npc.name}
                                detail={npcDetail(npc)}
                                token={token}
                                isOwn={false}
                                selected={!!token && selected.has(token.id)}
                                placeable={canPlace && !token ? { kind: "NPC", npcId: npc.id } : undefined}
                                badge={isGm && npc.visibility === "GM_ONLY"
                                    ? <span className="rounded bg-amber-100 px-1 text-[10px] text-amber-800 dark:bg-amber-950 dark:text-amber-300" title="GM only">GM</span>
                                    : undefined}
                            />
                        );
                    })}
                    {shownExtras.map(token => (
                        <Row key={`t${token.id}`} {...shared} kind="NPC" name={token.name} token={token} isOwn={false} selected={selected.has(token.id)} />
                    ))}
                </Group>

                <Group id="enemies" title="Enemies" icon={<Skull size={14} />} count={enemies.length} tone="text-red-500">
                    {tokens == null ? (
                        <Empty>{isGm ? "Pick a map to add enemies." : "No enemies in sight."}</Empty>
                    ) : enemies.length === 0 && !isGm ? (
                        <Empty>No enemies in sight.</Empty>
                    ) : null}
                    {enemies.length > 1 && (
                        <li className="flex items-center gap-1 px-2 pb-1">
                            <FindField value={search} onChange={setSearch} placeholder="Find (name, E12, bloodied)" label="Find an enemy" />
                            <select
                                value={sort}
                                onChange={event => {
                                    const value = event.target.value as EnemySort;
                                    setSort(value);
                                    localStorage.setItem(SORT_KEY, value);
                                }}
                                aria-label="Sort enemies"
                                className="rounded border border-zinc-300 bg-white px-1 py-0.5 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                            >
                                {ENEMY_SORTS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                            </select>
                        </li>
                    )}
                    {isGm && fallen.length > 0 && !found && (
                        <li className="px-2 pb-1">
                            <button
                                type="button"
                                onClick={() => onRemoveMany(fallen.map(token => token.id))}
                                onMouseEnter={() => onHover(fallen.map(token => token.id))}
                                onMouseLeave={() => onHover([])}
                                title="Take every enemy at 0 HP off the map (Ctrl+Z puts them back)"
                                className="flex items-center gap-1 rounded border border-zinc-300 px-1.5 py-0.5 text-xs text-zinc-600 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-400 dark:hover:bg-zinc-800"
                            >
                                <Trash2 size={12} /> Clear the fallen ({fallen.length})
                            </button>
                        </li>
                    )}
                    {found && found.length === 0 && <Empty>No enemy matches.</Empty>}
                    {found?.map(token => (
                        <Row key={token.id} {...shared} kind="ENEMY" name={token.name} token={token} alike={enemiesLike(token, enemies)} isOwn={false} selected={selected.has(token.id)} />
                    ))}
                    {!found && enemyEntries(sortedEnemies).map(entry => entry.kind === "token" ? (
                        <Row key={entry.token.id} {...shared} kind="ENEMY" name={entry.token.name} token={entry.token} alike={enemiesLike(entry.token, enemies)} isOwn={false} selected={selected.has(entry.token.id)} />
                    ) : (
                        <EnemyGroup
                            key={entry.id}
                            id={entry.id}
                            name={entry.name}
                            tokens={entry.tokens}
                            selected={entry.tokens.length > 0 && entry.tokens.every(token => selected.has(token.id))}
                            onSelect={() => onSelectMany(entry.tokens.map(token => token.id))}
                            onChange={request => onGroupChange(entry.id, request)}
                            onUngroup={() => onUngroup(entry.id)}
                            onRemove={() => onRemoveMany(entry.tokens.map(token => token.id))}
                            onHover={onHover}
                        >
                            {entry.tokens.map(token => (
                                <Row key={token.id} {...shared} kind="ENEMY" name={token.name} token={token} alike={entry.tokens.filter(other => other.id !== token.id)} isOwn={false} selected={selected.has(token.id)} />
                            ))}
                        </EnemyGroup>
                    ))}
                    {canPlace && <AddEnemyForm onAdd={onAddEnemies} />}
                </Group>
            </div>
        </aside>
    );
}
