import { joinLink } from "../../invites/invitation";
import QrCode from "../../invites/QrCode";

/** For people in the room who aren't in the campaign yet. Over everything, also before a session starts. */
export default function ScreenInvite({ campaignName, code }: { campaignName: string; code: string }) {
    return (
        <section aria-label="Join the campaign" className="absolute inset-0 z-55 flex flex-wrap items-center justify-center gap-[5vmin] bg-linear-to-b from-indigo-950 via-zinc-950 to-black p-[5vmin]">
            <QrCode text={joinLink(code)} label="QR code to join" className="size-[min(62vh,80vw)]" />
            <div className="max-w-[90vw] text-center landscape:max-w-[40vw]">
                <p className="text-[clamp(1.1rem,2.2vw,3rem)] text-indigo-300">Scan to join</p>
                <h1 className="break-words text-[clamp(1.75rem,4.5vw,6rem)] font-bold leading-tight text-zinc-100">{campaignName}</h1>
                <p className="mt-[3vh] text-[clamp(1rem,1.6vw,2.2rem)] text-zinc-400">Or enter this code in MythKeeper:</p>
                <p className="font-mono text-[clamp(1.5rem,3vw,4rem)] font-semibold tracking-widest text-zinc-100">{code}</p>
            </div>
        </section>
    );
}
