import { useState } from "react";

import { useHandouts } from "../hooks/useHandouts";
import HandoutList from "./HandoutList";
import HandoutViewer from "./HandoutViewer";

interface Props {
    campaignId: string;
    canManage: boolean;
    myUsername: string;
    /** Bumped by the workspace when a handout changed. */
    refreshKey: number;
}

/** The campaign page's handouts: GMs prepare them here, players find what they were shown. */
export default function CampaignHandouts({ campaignId, canManage, myUsername, refreshKey }: Props) {
    const data = useHandouts(campaignId, myUsername, refreshKey);
    const [openId, setOpenId] = useState<string | null>(null);
    const opened = data.handouts?.find(handout => handout.id === openId);

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Handouts</h2>
            <p className="mb-4 text-sm text-zinc-500">
                {canManage ? "Players see only what you showed them" : "What your GM showed you"}
            </p>
            <HandoutList
                campaignId={campaignId}
                canManage={canManage}
                data={data}
                onOpen={handout => {
                    setOpenId(handout.id);
                    data.markSeen(handout.id);
                }}
            />
            {opened && <HandoutViewer key={opened.id} handout={opened} onClose={() => setOpenId(null)} />}
        </div>
    );
}
