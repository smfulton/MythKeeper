import { useEffect, useRef, type ReactNode } from "react";
import { X } from "lucide-react";

interface Props {
    title: string;
    /** Beside the title. */
    note?: ReactNode;
    onClose: () => void;
    /** Esc does nothing while typing, and a click outside never closes it, so a form isn't lost. */
    holdsForm?: boolean;
    className?: string;
    children: ReactNode;
}

/** A window over the page. The browser keeps the focus inside it and gives it back afterwards. */
export default function Dialog({ title, note, onClose, holdsForm = false, className = "max-w-3xl", children }: Props) {
    const ref = useRef<HTMLDialogElement>(null);

    useEffect(() => {
        const dialog = ref.current;
        dialog?.showModal();
        // Not the close button: someone typing just then would close it at once.
        dialog?.focus();
        return () => dialog?.close();
    }, []);

    return (
        <dialog
            ref={ref}
            tabIndex={-1}
            aria-label={title}
            onCancel={event => {
                event.preventDefault();
                if (!(holdsForm && document.activeElement?.matches("input, textarea, select"))) {
                    onClose();
                }
            }}
            onClose={() => {
                // The browser may close it by itself; after a close of ours it is gone or open again.
                if (ref.current && !ref.current.open) {
                    onClose();
                }
            }}
            onClick={event => {
                if (!holdsForm && event.target === ref.current) {
                    onClose();
                }
            }}
            className={`m-auto max-h-[90vh] w-[calc(100vw-2rem)] overflow-hidden rounded-xl border border-zinc-200 bg-white p-0 text-zinc-900 shadow-2xl
                outline-none backdrop:bg-black/70 dark:scheme-dark dark:border-zinc-800 dark:bg-zinc-950 dark:text-zinc-100 ${className}`}
        >
            {/* Fills the dialog, so that only a click outside reaches the dialog itself. */}
            <div className="flex max-h-[calc(90vh-2px)] flex-col">
                <div className="flex items-start gap-3 border-b border-zinc-200 px-5 py-3 dark:border-zinc-800">
                    <div className="min-w-0 flex-1">
                        <h2 className="break-words text-lg font-semibold">{title}</h2>
                        {note && <div className="text-xs text-zinc-500">{note}</div>}
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label="Close"
                        className="rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                    >
                        <X size={18} />
                    </button>
                </div>
                <div className="min-h-0 flex-1 overflow-auto p-5">{children}</div>
            </div>
        </dialog>
    );
}
