import { ExternalLink, X } from "lucide-react";

import CharacterSheet from "../../../characters/sheet/components/CharacterSheet";

interface Props {
    campaignId: string;
    characterId: string;
    /** The characters whose sheets this user may change, to switch between. */
    choices: { id: string; name: string }[];
    onChoose: (characterId: string) => void;
    /** The sheet's own page. */
    link: string;
    live: boolean;
    version: number;
    onUnsaved: (unsaved: boolean) => void;
    onClose: () => void;
}

const iconButton = "rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100";

/**
 * A character's sheet beside the map. Where there is no room for both, it lies over the map's right
 * side, and on phones over all of it. The live page's shortcuts leave its keys alone.
 */
export default function SheetPanel({ campaignId, characterId, choices, onChoose, link, live, version, onUnsaved, onClose }: Props) {
    const name = choices.find(choice => choice.id === characterId)?.name ?? "Character sheet";
    return (
        <aside
            data-own-keys
            aria-label={`Character sheet: ${name}`}
            className="absolute inset-0 z-40 flex flex-col bg-zinc-50 dark:bg-zinc-950 @2xl:left-auto @2xl:w-[26rem] @2xl:border-l @2xl:border-zinc-200
                @2xl:shadow-2xl @5xl:static @5xl:shrink-0 @5xl:shadow-none dark:@2xl:border-zinc-800"
        >
            <header className="flex items-center gap-1 border-b border-zinc-200 bg-white px-3 py-1.5 dark:border-zinc-800 dark:bg-zinc-950">
                {choices.length > 1 ? (
                    <select
                        value={characterId}
                        onChange={event => onChoose(event.target.value)}
                        aria-label="Whose sheet"
                        className="field field-sm min-w-0 flex-1 font-semibold"
                    >
                        {!choices.some(choice => choice.id === characterId) && <option value={characterId}>{name}</option>}
                        {choices.map(choice => <option key={choice.id} value={choice.id}>{choice.name}</option>)}
                    </select>
                ) : (
                    <h2 className="min-w-0 flex-1 truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100" title={name}>{name}</h2>
                )}
                <a href={link} target="_blank" rel="noreferrer" aria-label="Open in a new tab" title="Open in a new tab" className={iconButton}>
                    <ExternalLink size={16} />
                </a>
                <button type="button" onClick={onClose} aria-label="Close the sheet" title="Close the sheet" className={iconButton}>
                    <X size={18} />
                </button>
            </header>
            <div className="min-h-0 flex-1 overflow-y-auto p-3">
                <CharacterSheet
                    // Another character is another sheet: nothing of the last one stays.
                    key={characterId}
                    campaignId={campaignId}
                    characterId={characterId}
                    panel={{ live, version, onUnsaved }}
                />
            </div>
        </aside>
    );
}
