import { DICE_HELP, LIVE_COMMANDS } from "../types/live";

interface Props {
    isGm: boolean;
    /** Puts the command into the message box. */
    onPick: (command: string) => void;
    showAdvantage: boolean;
    onShowAdvantageChange: (show: boolean) => void;
}

export default function LiveHelp({ isGm, onPick, showAdvantage, onShowAdvantageChange }: Props) {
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
            <p className="mt-2 text-xs text-zinc-500">
                {DICE_HELP} Anything without a / is chat. Pick who you speak as next to the message box; the dice tray rolls
                with one click (Shift-click rolls to the GM).
            </p>
            <label className="mt-2 flex items-center gap-2 text-xs text-zinc-600 dark:text-zinc-400">
                <input
                    type="checkbox"
                    checked={showAdvantage}
                    onChange={e => onShowAdvantageChange(e.target.checked)}
                />
                Show advantage / disadvantage buttons in the dice tray
            </label>
        </div>
    );
}
