import { MapPin, Pencil, Trash2 } from "lucide-react";

import ExpandableText from "../../components/ExpandableText";
import { GmNotes, GmOnlyBadge } from "../../components/GmOnly";
import { sizeLabel } from "../../types/creatureSize";
import { npcPicture, setNpcPicture } from "../../pictures/pictureApi";
import PicturePicker from "../../pictures/PicturePicker";
import { NPC_STATUS_LABELS, type NpcResponse, type NpcStatus } from "../types/npc";

interface Props {
    npc: NpcResponse;
    onEdit: () => void;
    /** Its picture changed. */
    onChanged: () => void;
    onDelete: () => void;
}

const statusClass: Record<NpcStatus, string> = {
    ALIVE: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-400",
    DEAD: "bg-red-500/15 text-red-700 dark:text-red-400",
    UNKNOWN: "bg-zinc-500/15 text-zinc-600 dark:text-zinc-400"
};

export default function NpcCard({ npc, onEdit, onChanged, onDelete }: Props) {
    return (
        <article id={`npc-${npc.id}`} className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
            <div className="flex items-start justify-between gap-3">
                <PicturePicker
                    picture={npcPicture(npc)}
                    name={npc.name}
                    editable={npc.editable}
                    onChange={image => setNpcPicture(npc.campaignId, npc.id, image).then(onChanged)}
                />
                <div className="min-w-0 flex-1">
                    <h3 className="break-words font-medium text-zinc-900 dark:text-zinc-100">
                        {npc.name}
                    </h3>
                    {npc.title && <p className="text-sm text-zinc-500">{npc.title}</p>}
                </div>

                {npc.editable && (
                    <div className="flex shrink-0 gap-1">
                        <button
                            onClick={onEdit}
                            aria-label={`Edit ${npc.name}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                        >
                            <Pencil size={16} />
                        </button>
                        <button
                            onClick={onDelete}
                            aria-label={`Delete ${npc.name}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                        >
                            <Trash2 size={16} />
                        </button>
                    </div>
                )}
            </div>

            {npc.locationName && (
                <p className="mt-1 flex items-center gap-1 text-xs text-zinc-500">
                    <MapPin size={12} />
                    {npc.locationName}
                </p>
            )}

            <div className="mt-2 flex flex-wrap gap-1.5">
                <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${statusClass[npc.status]}`}>
                    {NPC_STATUS_LABELS[npc.status]}
                </span>
                {npc.creatureSize !== "MEDIUM" && (
                    <span className="rounded-full bg-zinc-500/15 px-2 py-0.5 text-xs font-medium text-zinc-600 dark:text-zinc-400">
                        {sizeLabel(npc.creatureSize)}
                    </span>
                )}
                {npc.visibility === "GM_ONLY" && <GmOnlyBadge />}
            </div>

            {npc.description && (
                <div className="mt-2">
                    <ExpandableText text={npc.description} previewLength={180} />
                </div>
            )}

            {npc.gmNotes && <GmNotes notes={npc.gmNotes} />}
        </article>
    );
}
