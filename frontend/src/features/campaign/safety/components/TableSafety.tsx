import { useState } from "react";
import { Shield, X } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import Dialog from "../../../../components/ui/Dialog";
import { useSafetyTopics } from "../hooks/useSafetyTopics";
import { tapXCard } from "../services/safetyApi";
import SafetyTopicList from "./SafetyTopicList";

interface Props {
    campaignId: string;
    canManage: boolean;
    /** Changes when the lines and veils should load again. */
    version: number;
    /** The X-card needs a running session. */
    live: boolean;
    className: string;
}

/** The live page's X-card and its lines and veils. */
export default function TableSafety({ campaignId, canManage, version, live, className }: Props) {
    const data = useSafetyTopics(campaignId, version);
    const [open, setOpen] = useState<"card" | "topics" | null>(null);
    const close = () => setOpen(null);

    return (
        <>
            {live && (
                <button type="button" onClick={() => setOpen("card")} aria-label="X-card" title="X-card: stop what is happening, without saying who you are" className={className}>
                    <X size={16} strokeWidth={3} className="text-red-500" />
                </button>
            )}
            <button type="button" onClick={() => setOpen("topics")} aria-label="Lines and veils" title="Lines and veils" className={className}>
                <Shield size={16} />
            </button>
            {open === "card" && (
                <Dialog title="X-card" onClose={close} className="max-w-md">
                    <XCard campaignId={campaignId} canManage={canManage} onClose={close} />
                </Dialog>
            )}
            {open === "topics" && (
                <Dialog title="Lines and veils" note="Everyone can add to it, and nobody is told who did" onClose={close} holdsForm className="max-w-2xl">
                    <SafetyTopicList campaignId={campaignId} canManage={canManage} data={data} />
                </Dialog>
            )}
        </>
    );
}

function XCard({ campaignId, canManage, onClose }: { campaignId: string; canManage: boolean; onClose: () => void }) {
    const [sending, setSending] = useState(false);
    const [error, setError] = useState("");

    async function tap() {
        setSending(true);
        setError("");
        try {
            await tapXCard(campaignId);
            // Nothing stays on the screen that someone looking over a shoulder, or a shared screen, could show.
            onClose();
        } catch (err) {
            setError(getErrorMessage(err, "Your GM was not told. Try again, or say it out loud."));
            setSending(false);
        }
    }

    return (
        <div className="space-y-4 text-sm text-zinc-700 dark:text-zinc-300">
            <p>
                Is something in the game not okay for you? Tap the card, and the GM will pause and skip or change it.
                You don't have to explain. This window closes once the GM has been told.
            </p>
            <p>
                {canManage
                    ? "The GMs, you included, see \"Someone tapped the X-card\", never who. Players are told nothing."
                    : "Your GM sees \"Someone tapped the X-card\", never who. The other players are told nothing. It isn't stored who tapped. (If you are the only player, your GM can guess.)"}
            </p>
            {error && <p className="text-red-500" role="alert">{error}</p>}
            <button
                type="button"
                onClick={() => void tap()}
                disabled={sending}
                className="flex w-full items-center justify-center gap-2 rounded-lg bg-red-600 py-4 text-lg font-semibold text-white hover:bg-red-500 disabled:opacity-50"
            >
                <X size={24} strokeWidth={3} /> Tap the X-card
            </button>
        </div>
    );
}
