import { useRef, useState } from "react";
import { ImagePlus, X } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { shrinkPicture, type Picture } from "./picture";
import { usePicture } from "./usePicture";

interface Props {
    picture: Picture | null;
    /** Whose it is, for screen readers. */
    name: string;
    editable: boolean;
    /** Saves the new picture, or takes it away with null. */
    onChange: (image: Blob | null) => Promise<unknown>;
    className?: string;
}

/**
 * The round picture of a character, an NPC or enemies, as their tokens show it. For who may change it, it is
 * a button that opens the file chooser, with one beside it to take the picture away. Others see nothing
 * when there is no picture.
 */
export default function PicturePicker({ picture, name, editable, onChange, className = "size-12" }: Props) {
    const url = usePicture(picture);
    const input = useRef<HTMLInputElement>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function change(file: File | null) {
        setBusy(true);
        setError("");
        let image: Blob | null;
        try {
            image = file && await shrinkPicture(file);
        } catch (err) {
            setError(err instanceof Error ? err.message : "That picture could not be read.");
            setBusy(false);
            return;
        }
        try {
            await onChange(image);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the picture."));
        } finally {
            setBusy(false);
        }
    }

    if (!editable) {
        return url && <img src={url} alt="" draggable={false} className={`shrink-0 rounded-full object-cover ${className}`} />;
    }

    const label = picture ? `Change the picture of ${name}` : `Add a picture of ${name}`;
    return (
        <div className="shrink-0">
            <div className={`relative ${className}`}>
                <button
                    type="button"
                    onClick={() => input.current?.click()}
                    disabled={busy}
                    aria-label={label}
                    title={`${picture ? "Change" : "Add"} the picture (shown on the map)`}
                    className={`flex size-full items-center justify-center overflow-hidden rounded-full text-zinc-400 hover:text-zinc-900 disabled:opacity-50 dark:hover:text-zinc-100
                        ${url ? "hover:ring-2 hover:ring-indigo-400" : "border border-dashed border-zinc-400 dark:border-zinc-600"}`}
                >
                    {url ? <img src={url} alt="" draggable={false} className="size-full object-cover" /> : <ImagePlus size={16} />}
                </button>
                {picture && !busy && (
                    <button
                        type="button"
                        onClick={() => void change(null)}
                        aria-label={`Remove the picture of ${name}`}
                        title="Remove the picture"
                        className="absolute -right-1 -top-1 rounded-full bg-zinc-700 p-0.5 text-white hover:bg-red-600"
                    >
                        <X size={10} />
                    </button>
                )}
            </div>
            <input
                ref={input}
                type="file"
                accept="image/png,image/jpeg,image/webp"
                className="hidden"
                aria-hidden
                tabIndex={-1}
                onChange={event => {
                    const file = event.target.files?.[0];
                    event.target.value = ""; // so the same file can be chosen again
                    if (file) {
                        void change(file);
                    }
                }}
            />
            {error && <p role="alert" className="mt-1 max-w-40 text-xs text-red-500">{error}</p>}
        </div>
    );
}
