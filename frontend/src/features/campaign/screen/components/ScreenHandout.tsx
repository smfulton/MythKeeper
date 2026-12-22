import { usePicture } from "../../pictures/usePicture";
import { screenHandoutPicture, type ScreenState } from "../services/screenApi";

/** The more there is to read, the smaller the letters, so that it fits without scrolling when it can. */
function textSize(length: number): string {
    return length < 250 ? "text-[clamp(1.25rem,2.6vw,3.5rem)]"
        : length < 800 ? "text-[clamp(1.1rem,1.9vw,2.5rem)]"
            : "text-[clamp(1rem,1.3vw,1.8rem)]";
}

/** A handout over the whole screen. */
export default function ScreenHandout({ handout }: { handout: NonNullable<ScreenState["handout"]> }) {
    const url = usePicture(screenHandoutPicture(handout.imageId));
    return (
        <section aria-label={`Handout: ${handout.title}`} className="absolute inset-0 z-30 flex flex-col items-center gap-[2vh] bg-black/90 p-[3vmin]">
            <h2 className="shrink-0 text-center text-[clamp(1.25rem,2.4vw,3.5rem)] font-bold text-zinc-100">{handout.title}</h2>
            <div className="flex min-h-0 w-full flex-1 items-center justify-center gap-[3vw]">
                {url && (
                    <img src={url} alt={handout.title} draggable={false} className={`max-h-full min-w-0 rounded-lg object-contain ${handout.body ? "max-w-[58%]" : "max-w-full"}`} />
                )}
                {handout.body && (
                    <p className={`max-h-full max-w-[60ch] overflow-y-auto whitespace-pre-wrap break-words leading-relaxed text-zinc-100 ${textSize(handout.body.length)}`}>
                        {handout.body}
                    </p>
                )}
            </div>
        </section>
    );
}
