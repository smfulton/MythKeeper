import { useState } from "react";
import { ScrollText } from "lucide-react";

import Dialog from "../../../../components/ui/Dialog";
import { useHandouts } from "../hooks/useHandouts";
import { countNew } from "../utils/handouts";
import HandoutList from "./HandoutList";
import HandoutViewer from "./HandoutViewer";

interface Props {
    campaignId: string;
    canManage: boolean;
    myUsername: string;
    /** Changes when they should load again. */
    version: number;
    /** The one that is open over the table: picked here, or just shown by a GM. */
    openId: string | null;
    onOpen: (id: string | null) => void;
    className: string;
    onScreen?: { id: string | null; show: (id: string | null) => Promise<void> };
}

/** The live page's Handouts button with its window, and the handout that is open. */
export default function TableHandouts({ campaignId, canManage, myUsername, version, openId, onOpen, className, onScreen }: Props) {
    const data = useHandouts(campaignId, myUsername, version);
    const [listOpen, setListOpen] = useState(false);
    // Gone from the list (taken back, deleted): it closes by itself.
    const opened = data.handouts?.find(handout => handout.id === openId);
    const unread = canManage ? 0 : countNew((data.handouts ?? []).filter(handout => handout.id !== openId), data.seen);
    const label = unread > 0 ? `Handouts (${unread} new)` : "Handouts";

    return (
        <>
            <button type="button" onClick={() => setListOpen(true)} aria-label={label} title={label} className={`relative ${className}`}>
                <ScrollText size={16} />
                {unread > 0 && (
                    <span aria-hidden className="absolute -right-1.5 -top-1.5 rounded-full bg-indigo-600 px-1.5 text-[10px] font-semibold leading-4 text-white">
                        {unread}
                    </span>
                )}
            </button>
            {listOpen && (
                <Dialog
                    title="Handouts"
                    note={canManage ? "Players see only what you showed them" : "What your GM showed you"}
                    onClose={() => setListOpen(false)}
                    holdsForm={canManage}
                    className="max-w-2xl"
                >
                    <HandoutList campaignId={campaignId} canManage={canManage} data={data} onOpen={handout => onOpen(handout.id)} onScreen={onScreen} />
                </Dialog>
            )}
            {opened && (
                <HandoutViewer
                    key={opened.id}
                    handout={opened}
                    onClose={() => {
                        data.markSeen(opened.id);
                        onOpen(null);
                    }}
                />
            )}
        </>
    );
}
