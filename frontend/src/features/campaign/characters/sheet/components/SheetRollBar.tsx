import { useCallback, useEffect } from "react";
import { Link } from "react-router-dom";

import RollOptions from "../../../live/components/dice/RollOptions";
import RollView from "../../../live/components/dice/RollView";
import type { Edge } from "../../../live/components/dice/trayCommand";
import { useLiveSocket } from "../../../live/hooks/useLiveSocket";
import { getLiveState } from "../../../live/services/liveApi";
import type { RollMode } from "../../../live/types/live";
import type { SheetRollResponse } from "../types/sheet";
import type { RollTarget } from "../utils/rolls";

/** What was rolled last, and the damage that can follow it. */
export interface LastRoll {
    result: SheetRollResponse;
    damage: RollTarget | null;
    /** It was a Shift-click; its damage goes to the same people. */
    toGm: boolean;
}

interface Props {
    campaignId: string;
    livePath: string;
    /** Beside the map: the live page tells what happens, so this opens no connection of its own. */
    inPanel: boolean;
    live: boolean;
    onLiveChange: (live: boolean) => void;
    /** Someone changed a character of the campaign, perhaps this one. */
    onCharactersChanged: () => void;
    /** While editing nothing is rolled or counted. */
    hidden: boolean;
    /** This person can roll something on this sheet while a live session runs. */
    rollable: boolean;
    edge: Edge;
    onEdgeChange: (edge: Edge) => void;
    showAdvantage: boolean;
    mode: RollMode;
    onModeChange: (mode: RollMode) => void;
    busy: boolean;
    last: LastRoll | null;
    hasCriticals: boolean;
    onRollDamage: (critical: boolean) => void;
    /** Why the last roll or change didn't happen. */
    error: string;
}

/**
 * Follows the campaign's live session, so the sheet can roll while one is running, and shows at the
 * bottom of the screen how the next roll goes and what the last one gave.
 */
export default function SheetRollBar(props: Props) {
    const { campaignId, inPanel, live, onLiveChange, onCharactersChanged, busy, last, hasCriticals, error } = props;

    const load = useCallback(() => {
        getLiveState(campaignId)
            .then(state => onLiveChange(state.session !== null))
            // Without it there are no die buttons; the sheet itself still works.
            .catch(() => onLiveChange(false));
    }, [campaignId, onLiveChange]);

    // Also when the socket can't connect.
    useEffect(() => {
        if (!inPanel) {
            load();
        }
    }, [load, inPanel]);

    useLiveSocket(campaignId, event => {
        switch (event.type) {
            case "STARTED":
                onLiveChange(true);
                break;
            case "ENDED":
                onLiveChange(false);
                break;
            case "CHARACTERS_CHANGED":
                onCharactersChanged();
                break;
        }
    }, load, !inPanel);

    const canRoll = live && props.rollable;
    if (props.hidden || !(canRoll || last || error)) {
        return null;
    }

    const critical = last?.result.critical ?? false;
    const damageButton = (ofCritical: boolean) => (
        <button
            type="button"
            onClick={() => props.onRollDamage(ofCritical)}
            disabled={busy}
            className={`btn btn-sm ${ofCritical === critical ? "btn-primary" : "btn-secondary"}`}
        >
            {ofCritical ? "Critical damage" : "Damage"}
        </button>
    );

    return (
        <section
            aria-label="Rolls and changes"
            className={`sticky ${inPanel ? "-bottom-3" : "-bottom-6"} z-10 space-y-2 border-t border-zinc-200 bg-zinc-50 pb-3 pt-2 dark:border-zinc-800 dark:bg-zinc-950`}
        >
            <div aria-live="polite">
                {last && (
                    <div className="flex flex-wrap items-center gap-2">
                        <p className="min-w-0 break-words text-sm font-medium text-zinc-900 dark:text-zinc-100">
                            {last.result.label}
                            {critical && <span className="ml-2 text-emerald-600 dark:text-emerald-400">Critical hit!</span>}
                        </p>
                        <RollView roll={last.result.roll} />
                        {!last.result.message && (
                            <p className="text-xs text-zinc-500">Only shown here: no live session is running.</p>
                        )}
                        {canRoll && last.damage && (
                            <div className="flex flex-wrap gap-2">
                                {critical && hasCriticals && damageButton(true)}
                                {damageButton(false)}
                                {!critical && hasCriticals && damageButton(true)}
                            </div>
                        )}
                    </div>
                )}
            </div>
            {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
            {canRoll && <div className="flex flex-wrap items-center gap-2">
                {!inPanel && <Link to={props.livePath} className="text-xs text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">
                    Live session
                </Link>}
                <RollOptions
                    edge={props.edge}
                    onEdgeChange={props.onEdgeChange}
                    showAdvantage={props.showAdvantage}
                    mode={props.mode}
                    onModeChange={props.onModeChange}
                />
            </div>}
        </section>
    );
}
