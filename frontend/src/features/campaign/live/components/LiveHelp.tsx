import { DICE_HELP, LIVE_COMMANDS } from "../types/live";

interface Props {
    isGm: boolean;
    /** Puts the command into the message box. */
    onPick: (command: string) => void;
}

export default function LiveHelp({ isGm, onPick }: Props) {
    return (
        <div className="rounded-lg border border-zinc-200 bg-white p-3 text-sm dark:border-zinc-800 dark:bg-zinc-900">
            <ul className="space-y-1.5">
                {LIVE_COMMANDS.filter(command => isGm || !command.gmOnly).map(command => (
                    <li key={command.command} className="flex flex-wrap items-baseline gap-x-2">
                        <button
                            type="button"
                            onClick={() => onPick(command.command + " ")}
                            className="font-mono text-indigo-600 hover:underline dark:text-indigo-400"
                        >
                            {command.command}
                        </button>
                        <span className="text-zinc-600 dark:text-zinc-400">{command.description}</span>
                        <span className="min-w-0 break-words font-mono text-xs text-zinc-400">{command.example}</span>
                    </li>
                ))}
            </ul>
            <p className="mt-2 text-xs text-zinc-500">{DICE_HELP} Anything without a / is chat.</p>
        </div>
    );
}
