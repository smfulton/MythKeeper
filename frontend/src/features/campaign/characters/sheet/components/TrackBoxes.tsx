import type { SheetField } from "../types/sheet";

interface Props {
    field: SheetField;
    ticked: number;
    disabled?: boolean;
    onChange: (ticked: number) => void;
}

/** The boxes of a track, to tick. */
export default function TrackBoxes({ field, ticked, disabled, onChange }: Props) {
    return (
        <div className="flex flex-wrap gap-1.5 py-1">
            {Array.from({ length: field.boxes ?? 0 }, (_, index) => (
                <button
                    key={index}
                    type="button"
                    disabled={disabled}
                    aria-label={`${field.label}, box ${index + 1}`}
                    aria-pressed={index < ticked}
                    // Ticks up to here; the last ticked box unticks itself.
                    onClick={() => onChange(index + 1 === ticked ? index : index + 1)}
                    className={`h-7 w-7 rounded border disabled:opacity-60 ${index < ticked
                        ? "border-indigo-600 bg-indigo-600"
                        : "border-zinc-400 hover:border-indigo-500 dark:border-zinc-600"}`}
                />
            ))}
        </div>
    );
}
