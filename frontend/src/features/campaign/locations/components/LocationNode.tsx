import { ChevronDown, ChevronRight, MapPin, Pencil, Plus, Trash2, Users } from "lucide-react";

import ExpandableText from "../../components/ExpandableText";
import { GmNotes, GmOnlyBadge } from "../../components/GmOnly";
import { NPC_STATUS_LABELS } from "../../npcs/types/npc";
import { LOCATION_TYPE_LABELS, type LocationResponse } from "../types/location";

export interface TreeState {
    children: Map<string | null, LocationResponse[]>;
    /** Locations whose details are showing. */
    openIds: Set<string>;
    /** Locations whose sub-locations are hidden. */
    collapsedIds: Set<string>;
    toggleOpen: (id: string) => void;
    toggleCollapsed: (id: string) => void;
    onAddChild: (location: LocationResponse) => void;
    onEdit: (location: LocationResponse) => void;
    onDelete: (location: LocationResponse) => void;
}

interface Props {
    location: LocationResponse;
    depth: number;
    tree: TreeState;
}

/** One row of the location tree, its details when open, then its sub-locations. */
export default function LocationNode({ location, depth, tree }: Props) {

    const kids = tree.children.get(location.id) ?? [];
    const open = tree.openIds.has(location.id);
    const collapsed = tree.collapsedIds.has(location.id);

    return (
        <li>
            <div
                id={`location-${location.id}`}
                className="flex items-center gap-1 rounded-md py-1.5 pr-2 hover:bg-zinc-100 dark:hover:bg-zinc-900"
                style={{ paddingLeft: `${depth * 1.25}rem` }}
            >
                {kids.length > 0 ? (
                    <button
                        onClick={() => tree.toggleCollapsed(location.id)}
                        aria-label={`${collapsed ? "Show" : "Hide"} places inside ${location.name}`}
                        aria-expanded={!collapsed}
                        className="rounded p-0.5 text-zinc-500 hover:bg-zinc-200 dark:hover:bg-zinc-800"
                    >
                        {collapsed ? <ChevronRight size={16} /> : <ChevronDown size={16} />}
                    </button>
                ) : (
                    <span className="w-5" />
                )}

                <button
                    onClick={() => tree.toggleOpen(location.id)}
                    aria-expanded={open}
                    className="flex min-w-0 flex-1 items-center gap-2 text-left"
                >
                    <MapPin size={14} className="shrink-0 text-indigo-500" />
                    <span className="truncate font-medium text-zinc-900 dark:text-zinc-100">{location.name}</span>
                    <span className="shrink-0 text-xs text-zinc-500">{LOCATION_TYPE_LABELS[location.type]}</span>
                    {location.npcs.length > 0 && (
                        <span className="flex shrink-0 items-center gap-0.5 text-xs text-zinc-500" title="NPCs here">
                            <Users size={12} />
                            {location.npcs.length}
                        </span>
                    )}
                    {collapsed && kids.length > 0 && (
                        <span className="shrink-0 text-xs text-zinc-400">+{kids.length} inside</span>
                    )}
                </button>

                {location.visibility === "GM_ONLY" && <GmOnlyBadge />}
            </div>

            {open && (
                <div
                    className="mb-2 mr-2 rounded-lg bg-zinc-100 p-3 dark:bg-zinc-900"
                    style={{ marginLeft: `${depth * 1.25 + 1.5}rem` }}
                >
                    {location.description
                        ? <ExpandableText text={location.description} />
                        : <p className="text-sm italic text-zinc-400">No description yet.</p>}

                    {location.gmNotes && <GmNotes notes={location.gmNotes} />}

                    {location.npcs.length > 0 && (
                        <div className="mt-3">
                            <p className="text-xs font-medium text-zinc-500">NPCs here</p>
                            <ul className="mt-1 flex flex-wrap gap-1.5">
                                {location.npcs.map(npc => (
                                    <li
                                        key={npc.id}
                                        className="rounded-full bg-white px-2 py-0.5 text-xs text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300"
                                    >
                                        {npc.name}
                                        {npc.status !== "ALIVE" && (
                                            <span className="text-zinc-400"> · {NPC_STATUS_LABELS[npc.status]}</span>
                                        )}
                                    </li>
                                ))}
                            </ul>
                        </div>
                    )}

                    {location.editable && (
                        <div className="mt-3 flex flex-wrap gap-1">
                            <ActionButton onClick={() => tree.onAddChild(location)} icon={<Plus size={14} />}>
                                Add place inside
                            </ActionButton>
                            <ActionButton onClick={() => tree.onEdit(location)} icon={<Pencil size={14} />}>
                                Edit
                            </ActionButton>
                            <ActionButton onClick={() => tree.onDelete(location)} icon={<Trash2 size={14} />} danger>
                                Delete
                            </ActionButton>
                        </div>
                    )}
                </div>
            )}

            {kids.length > 0 && !collapsed && (
                <ul>
                    {kids.map(child => (
                        <LocationNode key={child.id} location={child} depth={depth + 1} tree={tree} />
                    ))}
                </ul>
            )}
        </li>
    );
}

interface ActionButtonProps {
    onClick: () => void;
    icon: React.ReactNode;
    children: React.ReactNode;
    danger?: boolean;
}

function ActionButton({ onClick, icon, children, danger }: ActionButtonProps) {
    return (
        <button
            onClick={onClick}
            className={`flex items-center gap-1 rounded px-2 py-1 text-xs font-medium ${
                danger
                    ? "text-red-600 hover:bg-red-500/10 dark:text-red-400"
                    : "text-zinc-600 hover:bg-zinc-200 dark:text-zinc-300 dark:hover:bg-zinc-800"
            }`}
        >
            {icon}
            {children}
        </button>
    );
}
