import { Dices } from "lucide-react";

interface Props {
    /** What it rolls, for people who can't see the sheet. */
    label: string;
    /** The value, when it is part of the button (a cell of a list). */
    text?: string;
    disabled: boolean;
    onRoll: (toGm: boolean) => void;
}

/** Rolls a value of the sheet into the live chat. Shift-click rolls to the GM whatever the mode. */
export default function RollButton({ label, text, disabled, onRoll }: Props) {
    return (
        <button
            type="button"
            onClick={event => onRoll(event.shiftKey)}
            disabled={disabled}
            aria-label={text ? `Roll ${label}: ${text}` : `Roll ${label}`}
            title={`Roll ${label} (Shift: to the GM)`}
            className="inline-flex min-h-8 min-w-8 shrink-0 items-center justify-center gap-1 whitespace-nowrap rounded-md border border-indigo-300 bg-white px-1.5 text-sm font-medium text-indigo-700 hover:bg-indigo-50 disabled:opacity-50 dark:border-indigo-800 dark:bg-zinc-950 dark:text-indigo-300 dark:hover:bg-indigo-950"
        >
            <Dices size={16} aria-hidden="true" />
            {text}
        </button>
    );
}
