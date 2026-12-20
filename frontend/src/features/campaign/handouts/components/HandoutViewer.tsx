import { useState } from "react";
import { Image as ImageIcon } from "lucide-react";

import Dialog from "../../../../components/ui/Dialog";
import { usePicture } from "../../pictures/usePicture";
import { handoutPicture } from "../services/handoutApi";
import type { HandoutResponse } from "../types/handout";
import { whoHasIt } from "../utils/handouts";

interface Props {
    handout: HandoutResponse;
    onClose: () => void;
}

/** One handout, over the page: the picture (press it for its real size) and the text under it. */
export default function HandoutViewer({ handout, onClose }: Props) {
    const picture = handoutPicture(handout);
    const url = usePicture(picture);
    const [fullSize, setFullSize] = useState(false);

    return (
        <Dialog title={handout.title} note={whoHasIt(handout)} onClose={onClose} className={fullSize ? "max-w-[95vw]" : "max-w-3xl"}>
            {picture && (url ? (
                <button
                    type="button"
                    onClick={() => setFullSize(current => !current)}
                    aria-label={fullSize ? "Fit the picture to the window" : "Show the picture in its real size"}
                    className={`mx-auto block ${fullSize ? "cursor-zoom-out" : "cursor-zoom-in"}`}
                >
                    <img
                        src={url}
                        alt={handout.title}
                        draggable={false}
                        className={fullSize ? "max-w-none" : `rounded object-contain ${handout.body ? "max-h-[55vh]" : "max-h-[72vh]"}`}
                    />
                </button>
            ) : (
                <div className="flex h-48 animate-pulse items-center justify-center rounded bg-zinc-100 text-zinc-400 dark:bg-zinc-900">
                    <ImageIcon size={28} aria-label="The picture isn't here yet" />
                </div>
            ))}
            {handout.body && (
                <p className={`whitespace-pre-wrap break-words leading-relaxed ${picture ? "mt-4" : ""}`}>{handout.body}</p>
            )}
        </Dialog>
    );
}
