import { useEffect, useState } from "react";

import { useLiveSocket } from "./useLiveSocket";
import { getLiveState } from "../services/liveApi";
import type { LiveEvent, LiveMessageResponse, LiveSessionResponse } from "../types/live";

export interface CampaignLive {
    /** The running live session, or null. */
    session: LiveSessionResponse | null;
    /** Its messages that arrived since the page opened (or reconnected), as this user may read them. */
    messages: LiveMessageResponse[];
    /** Changes when a session log entry may have changed: a note was added, or a session started or ended. */
    entriesVersion: number;
    /** Changes when an open chat log should load again: a session started or ended, or the connection was lost. */
    chatVersion: number;
    /** Changes when the handouts should load again. */
    handoutsVersion: number;
    /** Changes when the lines and veils should load again. */
    safetyVersion: number;
    /** Changes when the planned sessions and polls should load again. */
    scheduleVersion: number;
    /** Changes when the loot should load again: it changed, or the characters did. */
    lootVersion: number;
    /** Changes when the shared journal entries should load again. */
    journalVersion: number;
    sessionZeroVersion: number;
    /** GMs: a tap of the X-card that they haven't closed yet. */
    xCard: string | null;
    closeXCard: () => void;
}

/**
 * Keeps a campaign page (outside the live table) up to date with what happens at the live table.
 * Not enabled until the campaign has loaded, since only members may listen.
 */
export function useCampaignLive(campaignId: string, enabled: boolean): CampaignLive {
    const [session, setSession] = useState<LiveSessionResponse | null>(null);
    const [messages, setMessages] = useState<LiveMessageResponse[]>([]);
    const [entriesVersion, setEntriesVersion] = useState(0);
    const [chatVersion, setChatVersion] = useState(0);
    const [handoutsVersion, setHandoutsVersion] = useState(0);
    const [safetyVersion, setSafetyVersion] = useState(0);
    const [scheduleVersion, setScheduleVersion] = useState(0);
    const [lootVersion, setLootVersion] = useState(0);
    const [journalVersion, setJournalVersion] = useState(0);
    const [sessionZeroVersion, setSessionZeroVersion] = useState(0);
    const [xCard, setXCard] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;
        getLiveState(campaignId)
            .then(state => {
                if (!cancelled) {
                    setSession(state.session);
                    setXCard(current => state.xCardTap ?? current);
                }
            })
            .catch(() => {
                // The banner is optional; the rest of the page still works.
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, chatVersion]);

    function reload() {
        setMessages([]);
        setEntriesVersion(version => version + 1);
        setChatVersion(version => version + 1);
        setHandoutsVersion(version => version + 1);
        setSafetyVersion(version => version + 1);
        setScheduleVersion(version => version + 1);
        setLootVersion(version => version + 1);
    }

    function handleEvent(event: LiveEvent) {
        // The personal queue carries every campaign's private messages.
        if (event.campaignId !== campaignId) {
            return;
        }
        if (event.type === "STARTED" || event.type === "ENDED") {
            setSession(event.type === "STARTED" ? event.session ?? null : null);
            reload();
        } else if (event.type === "HANDOUTS_CHANGED" || event.type === "HANDOUT_SHOWN") {
            setHandoutsVersion(version => version + 1);
        } else if (event.type === "SAFETY_CHANGED") {
            setSafetyVersion(version => version + 1);
        } else if (event.type === "SCHEDULE_CHANGED") {
            setScheduleVersion(version => version + 1);
        } else if (event.type === "LOOT_CHANGED" || event.type === "CHARACTERS_CHANGED") {
            setLootVersion(version => version + 1);
        } else if (event.type === "JOURNAL_CHANGED") {
            setJournalVersion(version => version + 1);
        } else if (event.type === "SESSION_ZERO_CHANGED") {
            setSessionZeroVersion(version => version + 1);
        } else if (event.type === "X_CARD" && event.tapId) {
            setXCard(event.tapId);
        } else if (event.type === "MESSAGE" && event.message) {
            const message = event.message;
            setMessages(current => [...current, message]);
            if (message.kind === "PUBLIC_NOTE" || message.kind === "DM_NOTE") {
                setEntriesVersion(version => version + 1);
            }
        }
    }

    // Also on the first connect: something may have happened between loading the page and listening.
    useLiveSocket(campaignId, handleEvent, reload, enabled);

    return { session, messages, entriesVersion, chatVersion, handoutsVersion, safetyVersion, scheduleVersion, lootVersion, journalVersion, sessionZeroVersion, xCard, closeXCard: () => setXCard(null) };
}
