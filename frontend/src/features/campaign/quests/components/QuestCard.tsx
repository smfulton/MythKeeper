import { Coins, MapPin, Pencil, Trash2, User } from "lucide-react";

import ExpandableText from "../../components/ExpandableText";
import { GmNotes, GmOnlyBadge } from "../../components/GmOnly";
import { QUEST_STATUS_LABELS, type QuestResponse, type QuestStatus } from "../types/quest";

interface Props {
    quest: QuestResponse;
    onEdit: () => void;
    onDelete: () => void;
}

const statusClass: Record<QuestStatus, string> = {
    ACTIVE: "bg-indigo-500/15 text-indigo-700 dark:text-indigo-300",
    COMPLETED: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-400",
    FAILED: "bg-red-500/15 text-red-700 dark:text-red-400"
};

export default function QuestCard({ quest, onEdit, onDelete }: Props) {

    const finished = quest.status !== "ACTIVE";

    return (
        <article id={`quest-${quest.id}`} className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
            <div className="flex items-start justify-between gap-3">
                <h3 className={`font-medium ${finished ? "text-zinc-500" : "text-zinc-900 dark:text-zinc-100"}`}>
                    {quest.title}
                </h3>

                {quest.editable && (
                    <div className="flex shrink-0 gap-1">
                        <button
                            onClick={onEdit}
                            aria-label={`Edit ${quest.title}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                        >
                            <Pencil size={16} />
                        </button>
                        <button
                            onClick={onDelete}
                            aria-label={`Delete ${quest.title}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                        >
                            <Trash2 size={16} />
                        </button>
                    </div>
                )}
            </div>

            <div className="mt-1 flex flex-wrap gap-1.5">
                <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${statusClass[quest.status]}`}>
                    {QUEST_STATUS_LABELS[quest.status]}
                </span>
                {quest.visibility === "GM_ONLY" && <GmOnlyBadge />}
            </div>

            {(quest.giverName || quest.locationName || quest.reward) && (
                <dl className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-zinc-500">
                    {quest.giverName && (
                        <div className="flex items-center gap-1">
                            <dt><User size={12} aria-label="Given by" /></dt>
                            <dd>{quest.giverName}</dd>
                        </div>
                    )}
                    {quest.locationName && (
                        <div className="flex items-center gap-1">
                            <dt><MapPin size={12} aria-label="Where" /></dt>
                            <dd>{quest.locationName}</dd>
                        </div>
                    )}
                    {quest.reward && (
                        <div className="flex items-center gap-1">
                            <dt><Coins size={12} aria-label="Reward" /></dt>
                            <dd>{quest.reward}</dd>
                        </div>
                    )}
                </dl>
            )}

            {quest.description && (
                <div className="mt-2">
                    <ExpandableText text={quest.description} previewLength={200} />
                </div>
            )}

            {quest.gmNotes && <GmNotes notes={quest.gmNotes} />}
        </article>
    );
}
