import { useLoot } from "../hooks/useLoot";
import LootContent from "./LootContent";

interface Props {
    campaignId: string;
    canManage: boolean;
    /** Changes when the loot, the characters or the members changed. */
    version: string;
}

/** The party's loot on the campaign page. */
export default function CampaignLoot({ campaignId, canManage, version }: Props) {
    const data = useLoot(campaignId, version);
    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Party Loot</h2>
            <p className="mb-4 text-sm text-zinc-500">
                What the party found and who carries it; everyone sees this. Money and equipment on a character sheet are kept apart from it.
            </p>
            <LootContent campaignId={campaignId} isGm={canManage} data={data} />
        </div>
    );
}
