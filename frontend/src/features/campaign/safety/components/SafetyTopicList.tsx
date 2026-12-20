import { useState } from "react";
import { Pencil, Plus, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import type { SafetyTopics } from "../hooks/useSafetyTopics";
import { deleteSafetyTopic } from "../services/safetyApi";
import type { SafetyTopic } from "../types/safety";
import { groupTopics } from "../utils/safety";
import SafetyTopicForm from "./SafetyTopicForm";

interface Props {
    campaignId: string;
    canManage: boolean;
    data: SafetyTopics;
}

const iconButton = `
    rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900
    dark:hover:bg-zinc-800 dark:hover:text-zinc-100
`;

/** The lines and veils. Everyone may add one; GMs also change and delete them. */
export default function SafetyTopicList({ campaignId, canManage, data }: Props) {
    const { topics, error, reload } = data;
    /** The id being changed, or "new". */
    const [form, setForm] = useState<string | null>(null);
    const [actionError, setActionError] = useState("");

    const saved = () => {
        setForm(null);
        reload();
    };

    async function remove(topic: SafetyTopic) {
        if (!window.confirm(`Delete "${topic.text}"? If you didn't add it, ask the table first.`)) {
            return;
        }
        setActionError("");
        try {
            await deleteSafetyTopic(campaignId, topic.id);
            reload();
        } catch (err) {
            setActionError(getErrorMessage(err, "Could not delete it."));
        }
    }

    return (
        <div className="space-y-4">
            {(error || actionError) && <p className="text-sm text-red-500" role="alert">{actionError || error}</p>}
            {!topics && !error && <p className="text-sm text-zinc-500">Loading lines and veils...</p>}
            {topics && groupTopics(topics).map(group => (
                <section key={group.kind} aria-label={group.title}>
                    <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                        {group.title} <span className="font-normal text-zinc-500">{group.meaning}</span>
                    </h3>
                    {group.topics.length === 0 && <p className="mt-1 text-sm text-zinc-500">None yet.</p>}
                    <ul className="mt-1 space-y-1">
                        {group.topics.map(topic => form === topic.id ? (
                            <li key={topic.id}>
                                <SafetyTopicForm campaignId={campaignId} topic={topic} canManage={canManage} onSaved={saved} onCancel={() => setForm(null)} />
                            </li>
                        ) : (
                            <li key={topic.id} className="flex items-center gap-1 rounded-lg border border-zinc-200 px-3 py-1.5 text-sm dark:border-zinc-800">
                                <span className="min-w-0 flex-1 break-words text-zinc-800 dark:text-zinc-200">{topic.text}</span>
                                {canManage && (
                                    <>
                                        <button type="button" onClick={() => setForm(topic.id)} aria-label={`Edit ${topic.text}`} title="Edit" className={iconButton}>
                                            <Pencil size={14} />
                                        </button>
                                        <button type="button" onClick={() => void remove(topic)} aria-label={`Delete ${topic.text}`} title="Delete" className={`${iconButton} hover:text-red-600`}>
                                            <Trash2 size={14} />
                                        </button>
                                    </>
                                )}
                            </li>
                        ))}
                    </ul>
                </section>
            ))}
            {topics && (form === "new" ? (
                <SafetyTopicForm campaignId={campaignId} topic={null} canManage={canManage} onSaved={saved} onCancel={() => setForm(null)} />
            ) : (
                <button type="button" onClick={() => setForm("new")} className="flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500">
                    <Plus size={16} /> Add a line or veil
                </button>
            ))}
        </div>
    );
}
