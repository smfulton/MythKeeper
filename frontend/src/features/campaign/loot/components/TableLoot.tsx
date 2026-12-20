import { useState } from "react";
import { Gem } from "lucide-react";

import Dialog from "../../../../components/ui/Dialog";
import { useLoot } from "../hooks/useLoot";
import LootContent from "./LootContent";

interface Props {
    campaignId: string;
    canManage: boolean;
    /** Changes when the loot or the characters changed. */
    version: string;
    className: string;
}

/** The live page's Loot button and its window. The loot loads when the window opens. */
export default function TableLoot({ campaignId, canManage, version, className }: Props) {
    const [open, setOpen] = useState(false);
    return (
        <>
            <button type="button" onClick={() => setOpen(true)} aria-label="Party loot" title="Party loot" className={className}>
                <Gem size={16} />
            </button>
            {open && <LootDialog campaignId={campaignId} canManage={canManage} version={version} onClose={() => setOpen(false)} />}
        </>
    );
}

function LootDialog({ campaignId, canManage, version, onClose }: Omit<Props, "className"> & { onClose: () => void }) {
    const data = useLoot(campaignId, version);
    return (
        <Dialog title="Party loot" note="Money and equipment on a character sheet are kept apart from it" onClose={onClose} holdsForm className="max-w-3xl">
            <LootContent campaignId={campaignId} isGm={canManage} data={data} />
        </Dialog>
    );
}
