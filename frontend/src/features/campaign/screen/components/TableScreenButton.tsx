import { useEffect, useState } from "react";
import { Check, Copy, ExternalLink, MonitorPlay, RefreshCw } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import Dialog from "../../../../components/ui/Dialog";
import type { TableScreenControl } from "../hooks/useTableScreen";
import { changeTableScreen, newScreenLink, screenLink, showInviteOnScreen, showOnScreen, switchScreenOff, type TableScreenSettings } from "../services/tableScreenApi";

interface Props {
    campaignId: string;
    control: TableScreenControl;
    className: string;
}

/** How often the open window asks how many screens are connected. */
const WATCHING_MS = 5_000;

const SWITCHES: { key: keyof TableScreenSettings; label: string; note: string }[] = [
    { key: "curtain", label: "Curtain", note: "Covers everything with the campaign's name: for a break, or while you set up" },
    { key: "initiative", label: "Initiative", note: "The order beside the map, once someone has rolled" },
    { key: "dice", label: "Dice", note: "Public rolls pop up large. Rolls to the GM never show" },
    { key: "followTurn", label: "Follow the turn", note: "In combat the map glides to who acts. Your \"Look here\" moves it too" }
];

/** GMs: the live page's button for the table screen, with its link and its switches. */
export default function TableScreenButton({ campaignId, control, className }: Props) {
    const { screen, setScreen, reload } = control;
    const [open, setOpen] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [copied, setCopied] = useState(false);

    useEffect(() => {
        if (!open) {
            return;
        }
        reload();
        const timer = window.setInterval(reload, WATCHING_MS);
        return () => window.clearInterval(timer);
    }, [open, reload]);

    async function run(action: () => Promise<unknown>, fallback: string) {
        setBusy(true);
        setError("");
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, fallback));
        } finally {
            setBusy(false);
        }
    }

    const makeLink = () => run(async () => {
        setCopied(false);
        setScreen(await newScreenLink(campaignId));
    }, "Could not make the link.");

    const on = screen?.code != null;
    const link = screen?.code ? screenLink(screen.code) : "";
    const label = !on ? "Table screen: show the map on a TV" : screen.curtain ? "Table screen (curtain closed)" : "Table screen";
    const onlyHere = ["localhost", "127.0.0.1"].includes(window.location.hostname);

    return (
        <>
            <button type="button" onClick={() => setOpen(true)} aria-label={label} title={label} className={`relative ${className}`}>
                <MonitorPlay size={16} />
                {on && <span aria-hidden className={`absolute -right-1 -top-1 size-2.5 rounded-full ${screen.curtain ? "bg-amber-400" : screen.watching > 0 ? "bg-emerald-500" : "bg-zinc-400"}`} />}
            </button>
            {open && (
                <Dialog
                    title="Table screen"
                    note={!on ? undefined : screen.watching === 0 ? "On. No screen is connected" : `On. ${screen.watching} ${screen.watching === 1 ? "screen is" : "screens are"} connected`}
                    onClose={() => setOpen(false)}
                    className="max-w-lg"
                >
                    <div className="space-y-4 text-sm">
                        {error && <p role="alert" className="text-red-500">{error}</p>}
                        {!on ? (
                            <>
                                <p>
                                    Put the table on a TV or projector for everyone in the room: the map with its tokens, the
                                    initiative order and the dice. It shows only what players may see.
                                </p>
                                <p className="text-zinc-500">
                                    You get a private link that opens on any device without signing in. Whoever has it can watch, but not
                                    change anything, until you switch it off.
                                </p>
                                <button type="button" disabled={busy || !screen} onClick={() => void makeLink()} className="btn btn-primary">
                                    <MonitorPlay size={16} /> Switch on
                                </button>
                            </>
                        ) : (
                            <>
                                <div>
                                    <label htmlFor="screen-link" className="font-medium">Private link</label>
                                    <div className="mt-1 flex flex-wrap gap-2">
                                        <input id="screen-link" readOnly value={link} onFocus={event => event.target.select()} className="field field-sm min-w-0 flex-1 basis-60" />
                                        <button
                                            type="button"
                                            onClick={() => void run(async () => {
                                                await navigator.clipboard.writeText(link);
                                                setCopied(true);
                                            }, "Could not copy it. Select the link and copy it yourself.")}
                                            className="btn btn-sm btn-secondary"
                                        >
                                            {copied ? <Check size={14} /> : <Copy size={14} />} {copied ? "Copied" : "Copy"}
                                        </button>
                                        <a href={link} target="_blank" rel="noreferrer" className="btn btn-sm btn-primary">
                                            <ExternalLink size={14} /> Open
                                        </a>
                                    </div>
                                    <p className="mt-1 text-xs text-zinc-500">
                                        {onlyHere
                                            ? "MythKeeper runs on this computer only (localhost), so the link works here: open it and drag the window to your TV."
                                            : "Open it on the TV, or here and drag the window over. Anyone with the link can watch."}
                                    </p>
                                </div>

                                <ul className="space-y-2">
                                    {SWITCHES.map(({ key, label: name, note }) => (
                                        <li key={key}>
                                            <label className="flex cursor-pointer items-start gap-3 rounded-lg border border-zinc-200 p-2.5 dark:border-zinc-800">
                                                <input
                                                    type="checkbox"
                                                    checked={screen[key]}
                                                    disabled={busy}
                                                    onChange={event => {
                                                        const change = { [key]: event.target.checked };
                                                        void run(async () => setScreen(await changeTableScreen(campaignId, change)), "Could not change the table screen.");
                                                    }}
                                                    className="mt-0.5"
                                                />
                                                <span>
                                                    <span className="font-medium">{name}</span>
                                                    <span className="block text-xs text-zinc-500">{note}</span>
                                                </span>
                                            </label>
                                        </li>
                                    ))}
                                </ul>

                                {screen.handoutId ? (
                                    <div className="flex items-center justify-between gap-3 rounded-lg bg-indigo-50 p-2.5 dark:bg-indigo-950/40">
                                        <span>A handout covers the map.</span>
                                        <button
                                            type="button"
                                            disabled={busy}
                                            onClick={() => void run(async () => setScreen(await showOnScreen(campaignId, null)), "Could not put the handout away.")}
                                            className="btn btn-sm btn-secondary"
                                        >
                                            Put it away
                                        </button>
                                    </div>
                                ) : (
                                    <p className="text-xs text-zinc-500">To show a handout, use its screen button in the Handouts window.</p>
                                )}

                                <div className={`flex items-center justify-between gap-3 rounded-lg p-2.5 ${screen.invite ? "bg-indigo-50 dark:bg-indigo-950/40" : "border border-zinc-200 dark:border-zinc-800"}`}>
                                    <span>
                                        <span className="font-medium">{screen.invite ? "The join code covers the screen" : "Join code"}</span>
                                        <span className="block text-xs text-zinc-500">
                                            {onlyHere
                                                ? "A QR code for new players. Phones can't open it while MythKeeper runs on localhost"
                                                : "A QR code for new players in the room. Its invite lasts a day at most"}
                                        </span>
                                    </span>
                                    <button
                                        type="button"
                                        disabled={busy}
                                        onClick={() => void run(async () => setScreen(await showInviteOnScreen(campaignId, !screen.invite)), "Could not change the join code.")}
                                        className="btn btn-sm btn-secondary shrink-0"
                                    >
                                        {screen.invite ? "Put it away" : "Show it"}
                                    </button>
                                </div>

                                <div className="flex flex-wrap justify-between gap-2 border-t border-zinc-200 pt-4 dark:border-zinc-800">
                                    <button
                                        type="button"
                                        disabled={busy}
                                        onClick={() => {
                                            if (window.confirm("Make a new link? The old one stops working, also on screens that are open now.")) {
                                                void makeLink();
                                            }
                                        }}
                                        className="btn btn-sm btn-secondary"
                                    >
                                        <RefreshCw size={14} /> New link
                                    </button>
                                    <button
                                        type="button"
                                        disabled={busy}
                                        onClick={() => void run(async () => {
                                            await switchScreenOff(campaignId);
                                            setScreen({ ...screen, code: null, handoutId: null, invite: false, watching: 0 });
                                        }, "Could not switch it off.")}
                                        className="btn btn-sm btn-danger"
                                    >
                                        Switch off
                                    </button>
                                </div>
                            </>
                        )}
                    </div>
                </Dialog>
            )}
        </>
    );
}
