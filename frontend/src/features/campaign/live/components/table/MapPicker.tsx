import { Eye, EyeOff, Map as MapIcon } from "lucide-react";
import { Link } from "react-router-dom";

import type { CampaignMapResponse } from "../../../maps/types/map";

interface Props {
    /** The campaign's page, where maps are uploaded. */
    campaignLink: string;
    maps: CampaignMapResponse[];
    /** The map the GM is looking at (their preview, or what the players see). */
    viewedId: string | null;
    /** The map the players see. */
    activeId: string | null;
    busy: boolean;
    /** False between sessions: the GM can set maps up, but not show them yet. */
    canShow: boolean;
    onView: (mapId: string | null) => void;
    onShow: (mapId: string | null) => void;
}

/**
 * GM only. Picking a map previews it on your own screen; "Show to players" puts it on
 * everyone's. So you can look ahead without moving the table.
 */
export default function MapPicker({ campaignLink, maps, viewedId, activeId, busy, canShow, onView, onShow }: Props) {
    if (maps.length === 0) {
        return (
            <Link
                to={campaignLink}
                className="flex items-center gap-1 rounded-md border border-dashed border-zinc-300 px-2 py-1 text-xs text-zinc-500 hover:text-zinc-900 dark:border-zinc-700 dark:hover:text-zinc-100"
            >
                <MapIcon size={14} /> Upload maps in the campaign
            </Link>
        );
    }

    const previewing = viewedId !== activeId;

    return (
        <div className="flex items-center gap-2">
            <label className="flex items-center gap-1 text-xs text-zinc-500">
                <MapIcon size={14} />
                <span className="sr-only">Map</span>
                <select
                    value={viewedId ?? ""}
                    onChange={e => onView(e.target.value === "" ? null : e.target.value)}
                    className="max-w-44 rounded-md border border-zinc-300 bg-white px-2 py-1 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                >
                    <option value="">No map</option>
                    {maps.map(map => (
                        <option key={map.id} value={map.id}>
                            {map.name}{map.id === activeId ? " (players)" : ""}
                        </option>
                    ))}
                </select>
            </label>

            {!canShow ? null : previewing ? (
                <button
                    type="button"
                    onClick={() => onShow(viewedId)}
                    disabled={busy}
                    className="flex items-center gap-1 whitespace-nowrap rounded-md bg-indigo-600 px-2.5 py-1 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {viewedId == null ? <><EyeOff size={14} /> Hide map from players</> : <><Eye size={14} /> Show to players</>}
                </button>
            ) : activeId != null ? (
                <span className="flex items-center gap-1 whitespace-nowrap rounded-full bg-emerald-100 px-2 py-0.5 text-xs text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">
                    <Eye size={12} /> Players see this
                </span>
            ) : null}
        </div>
    );
}
