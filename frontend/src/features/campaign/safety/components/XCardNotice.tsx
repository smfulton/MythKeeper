import { useEffect, useRef } from "react";
import { X } from "lucide-react";

import { closeXCard } from "../services/safetyApi";

interface Props {
    campaignId: string;
    /** Also the key: with a new tap it comes up again, above everything. */
    tapId: string;
    onClose: () => void;
}

/** Tells a GM that someone tapped the X-card. Stays until they close it. */
export default function XCardNotice({ campaignId, tapId, onClose }: Props) {
    const ref = useRef<HTMLDivElement>(null);
    const button = useRef<HTMLButtonElement>(null);

    function close() {
        // If this fails, it comes back with the next load: better twice than never.
        closeXCard(campaignId, tapId).catch(() => {});
        onClose();
    }

    // A popover, so that it is also seen over an open dialog.
    useEffect(() => {
        const notice = ref.current;
        notice?.showPopover();
        return () => notice?.hidePopover();
    }, []);

    // While a dialog is open, the browser gives it every click, also one on this button.
    useEffect(() => {
        function onClick(event: MouseEvent) {
            const box = button.current?.getBoundingClientRect();
            const dialog = event.target instanceof HTMLDialogElement;
            if (dialog && box && event.clientX >= box.left && event.clientX <= box.right && event.clientY >= box.top && event.clientY <= box.bottom) {
                event.stopPropagation();
                close();
            }
        }
        document.addEventListener("click", onClick, true);
        return () => document.removeEventListener("click", onClick, true);
    });

    return (
        <div
            ref={ref}
            popover="manual"
            role="alert"
            className="fixed inset-x-0 bottom-auto top-20 m-auto w-[calc(100vw-2rem)] max-w-md rounded-xl border-2 border-red-600 bg-white p-4 text-zinc-900
                shadow-2xl dark:bg-zinc-950 dark:text-zinc-100"
        >
            <div className="flex items-start gap-3">
                <span className="rounded-md bg-red-600 p-2 text-white"><X size={24} strokeWidth={3} /></span>
                <div className="min-w-0 flex-1">
                    <p className="font-semibold">Someone tapped the X-card</p>
                    <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                        Pause, then skip or change what is happening. Don't ask who it was or why.
                    </p>
                </div>
                <button
                    ref={button}
                    type="button"
                    onClick={close}
                    className="rounded-md bg-red-600 px-3 py-2 text-sm text-white hover:bg-red-500"
                >
                    Got it
                </button>
            </div>
        </div>
    );
}
