import { ChevronDown, ChevronRight, ChevronsLeft, ChevronsRight, Shield, Skull, User, Users } from "lucide-react";
import type { ReactNode } from "react";

import type { PlayerCharacterResponse } from "../../../characters/types/character";
import type { NpcResponse } from "../../../npcs/types/npc";
import { useStoredFlag } from "../../utils/storage";

interface Props {
    characters: PlayerCharacterResponse[];
    npcs: NpcResponse[];
    isGm: boolean;
    myUsername?: string;
    collapsed: boolean;
    onCollapsedChange: (collapsed: boolean) => void;
}

interface GroupProps {
    id: string;
    title: string;
    icon: ReactNode;
    count: number;
    tone: string;
    children: ReactNode;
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

function Row({ name, detail, badge }: { name: string; detail?: string | null; badge?: ReactNode }) {
    return (
        <li className="flex items-center gap-2 rounded px-2 py-1.5 text-sm hover:bg-zinc-100 dark:hover:bg-zinc-900">
            <div className="min-w-0 flex-1">
                <p className="truncate text-zinc-900 dark:text-zinc-100" title={name}>{name}</p>
                {detail && <p className="truncate text-xs text-zinc-500" title={detail}>{detail}</p>}
            </div>
            {badge}
        </li>
    );
}

function Empty({ children }: { children: ReactNode }) {
    return <li className="px-2 py-1 text-xs text-zinc-500">{children}</li>;
}

/**
 * The left side of the tabletop: the party, NPCs and enemies. Collapses to a thin strip.
 * Tokens (map numbers, HP, placing) join these rows in the next milestone.
 */
export default function TablePanel({ characters, npcs, isGm, myUsername, collapsed, onCollapsedChange }: Props) {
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

    const npcDetail = (npc: NpcResponse) => [npc.title, npc.locationName].filter(Boolean).join(" · ") || null;

    return (
        <aside
            aria-label="Party, NPCs and enemies"
            className="flex h-full w-64 flex-col border-r border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-950"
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
                <Group id="players" title="Players" icon={<Users size={14} />} count={characters.length} tone="text-sky-500">
                    {characters.length === 0 && <Empty>No characters in this campaign yet.</Empty>}
                    {characters.map(character => (
                        <Row
                            key={character.id}
                            name={character.name}
                            detail={[
                                character.ownerDisplayName,
                                [character.race, character.className].filter(Boolean).join(" "),
                                `Level ${character.level}`
                            ].filter(Boolean).join(" · ")}
                            badge={character.ownerUsername === myUsername
                                ? <span title="Your character"><User size={14} className="text-sky-500" aria-label="Your character" /></span>
                                : undefined}
                        />
                    ))}
                </Group>

                <Group id="npcs" title="NPCs" icon={<Shield size={14} />} count={npcs.length} tone="text-amber-500">
                    {npcs.length === 0 && <Empty>{isGm ? "No NPCs yet." : "No NPCs have been shared yet."}</Empty>}
                    {npcs.map(npc => (
                        <Row
                            key={npc.id}
                            name={npc.name}
                            detail={npcDetail(npc)}
                            badge={isGm && npc.visibility === "GM_ONLY"
                                ? <span className="rounded bg-amber-100 px-1 text-[10px] text-amber-800 dark:bg-amber-950 dark:text-amber-300">GM</span>
                                : undefined}
                        />
                    ))}
                </Group>

                <Group id="enemies" title="Enemies" icon={<Skull size={14} />} count={0} tone="text-red-500">
                    <Empty>{isGm ? "No enemies yet. Enemies are added as map tokens." : "No enemies in sight."}</Empty>
                </Group>
            </div>
        </aside>
    );
}
