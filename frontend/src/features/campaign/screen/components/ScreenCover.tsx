/** The campaign's name over everything: a break, or nothing to show yet. */
export default function ScreenCover({ title, note }: { title: string; note?: string }) {
    return (
        <div className="absolute inset-0 z-50 flex flex-col items-center justify-center gap-[2vh] bg-linear-to-b from-indigo-950 via-zinc-950 to-black p-[5vw] text-center">
            <h1 className="break-words text-[clamp(2rem,6vw,8rem)] font-bold leading-tight text-zinc-100">{title}</h1>
            <div aria-hidden className="h-px w-[20vw] bg-indigo-400/60" />
            {note && <p className="text-[clamp(1rem,1.8vw,2.4rem)] text-zinc-400">{note}</p>}
        </div>
    );
}
