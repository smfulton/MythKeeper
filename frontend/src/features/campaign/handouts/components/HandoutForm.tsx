import { useEffect, useRef, useState } from "react";
import { ImagePlus, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { shrinkPicture } from "../../pictures/picture";
import { usePicture } from "../../pictures/usePicture";
import { handoutPicture, saveHandout } from "../services/handoutApi";
import { HANDOUT_MAX_BODY, HANDOUT_MAX_TITLE, HANDOUT_PICTURE_SIZE, type HandoutResponse } from "../types/handout";
import { isShown } from "../utils/handouts";

interface Props {
    campaignId: string;
    /** Null adds a new one. */
    handout: HandoutResponse | null;
    onSaved: (handout: HandoutResponse) => void;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;
const labelText = "text-zinc-600 dark:text-zinc-400";

/** Adds or changes a handout. Players see nothing of a new one until it is shown to them. */
export default function HandoutForm({ campaignId, handout, onSaved, onCancel }: Props) {
    const [title, setTitle] = useState(handout?.title ?? "");
    const [body, setBody] = useState(handout?.body ?? "");
    const [chosen, setChosen] = useState<{ blob: Blob; url: string } | null>(null);
    const [removed, setRemoved] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const fileInput = useRef<HTMLInputElement>(null);

    const savedUrl = usePicture(handout && !removed ? handoutPicture(handout) : null);
    const previewUrl = chosen?.url ?? savedUrl;
    const hasPicture = chosen != null || (handout?.imageId != null && !removed);

    const chosenUrl = chosen?.url;
    useEffect(() => () => {
        if (chosenUrl) {
            URL.revokeObjectURL(chosenUrl);
        }
    }, [chosenUrl]);

    async function choose(file: File | undefined) {
        if (!file) {
            return;
        }
        setError("");
        try {
            const blob = await shrinkPicture(file, HANDOUT_PICTURE_SIZE);
            setChosen({ blob, url: URL.createObjectURL(blob) });
        } catch (err) {
            setError(err instanceof Error ? err.message : "That picture could not be read.");
        }
    }

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        setBusy(true);
        setError("");
        try {
            onSaved(await saveHandout(campaignId, handout?.id ?? null, {
                title, body, picture: chosen?.blob ?? null, removePicture: removed && !chosen
            }));
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the handout."));
            setBusy(false);
        }
    }

    return (
        <form onSubmit={submit} className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 text-sm dark:border-zinc-800 dark:bg-zinc-900">
            <label className="block">
                <span className={labelText}>Title</span>
                <input value={title} onChange={e => setTitle(e.target.value)} maxLength={HANDOUT_MAX_TITLE} placeholder="A letter sealed in black wax" className={inputClass} autoFocus />
            </label>
            <label className="block">
                <span className={labelText}>Text</span>
                <textarea value={body} onChange={e => setBody(e.target.value)} maxLength={HANDOUT_MAX_BODY} rows={5} className={inputClass} />
            </label>

            <div className="flex flex-wrap items-center gap-3">
                {hasPicture && previewUrl && <img src={previewUrl} alt="" className="max-h-32 rounded" />}
                <button
                    type="button"
                    onClick={() => fileInput.current?.click()}
                    className="flex items-center gap-1 rounded-md border border-zinc-300 px-3 py-1.5 hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800"
                >
                    <ImagePlus size={16} /> {hasPicture ? "Another picture" : "Add a picture"}
                </button>
                {hasPicture && (
                    <button
                        type="button"
                        onClick={() => {
                            setChosen(null);
                            setRemoved(true);
                        }}
                        className="flex items-center gap-1 rounded-md px-2 py-1.5 text-zinc-500 hover:text-red-600"
                    >
                        <Trash2 size={14} /> No picture
                    </button>
                )}
                <input
                    ref={fileInput}
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    aria-label="Picture"
                    className="hidden"
                    onChange={e => {
                        void choose(e.target.files?.[0]);
                        e.target.value = "";
                    }}
                />
            </div>

            {error && <p className="text-red-500" role="alert">{error}</p>}

            <div className="flex items-center justify-end gap-2">
                <span className="mr-auto text-xs text-zinc-500">
                    {handout && isShown(handout) ? "Players who have it see the change at once." : "Players don't see it until you show it."}
                </span>
                <button type="button" onClick={onCancel} disabled={busy} className="rounded-md px-3 py-2 text-zinc-600 hover:bg-zinc-200 dark:text-zinc-400 dark:hover:bg-zinc-800">
                    Cancel
                </button>
                <button
                    type="submit"
                    disabled={busy || !title.trim() || !(body.trim() || hasPicture)}
                    className="rounded-md bg-indigo-600 px-3 py-2 text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {busy ? "Saving…" : "Save"}
                </button>
            </div>
        </form>
    );
}
