import { useSafetyTopics } from "../hooks/useSafetyTopics";
import SafetyTopicList from "./SafetyTopicList";

interface Props {
    campaignId: string;
    canManage: boolean;
    /** Bumped by the workspace when a line or veil changed. */
    refreshKey: number;
}

/** The campaign page's lines and veils, set in session zero. */
export default function CampaignSafety({ campaignId, canManage, refreshKey }: Props) {
    const data = useSafetyTopics(campaignId, refreshKey);

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Lines and veils</h2>
            <p className="mb-4 text-sm text-zinc-500">What this table keeps out of the game. Everyone can add to it, and nobody is told who did.</p>
            <SafetyTopicList campaignId={campaignId} canManage={canManage} data={data} />
        </div>
    );
}
