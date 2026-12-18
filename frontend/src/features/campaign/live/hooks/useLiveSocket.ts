import { useEffect, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";

import { getFreshToken, WS_URL } from "../../../../api/client";

import type { LiveEvent } from "../types/live";

export type LiveConnection = "connecting" | "connected" | "disconnected";

/**
 * Listens to a campaign's live events: the table topic plus this user's own queue
 * (GM-only and private messages). Reconnects on its own; `onConnect` runs on every
 * (re)connect, so the caller can reload anything missed while offline.
 */
export function useLiveSocket(
    campaignId: string,
    onEvent: (event: LiveEvent) => void,
    onConnect: () => void,
    enabled = true
): LiveConnection {
    const [connection, setConnection] = useState<LiveConnection>("connecting");

    // Keep the newest callbacks without reconnecting when they change.
    const handlers = useRef({ onEvent, onConnect });
    useEffect(() => {
        handlers.current = { onEvent, onConnect };
    });

    useEffect(() => {
        if (!enabled) {
            return;
        }
        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 3000,
            beforeConnect: async () => {
                // A token good for at least another minute, renewed if needed: the server only checks
                // it on CONNECT, so an open connection outlives it, but every reconnect needs a live one.
                client.connectHeaders = { Authorization: `Bearer ${(await getFreshToken()) ?? ""}` };
            },
            onConnect: () => {
                const deliver = (body: string) => handlers.current.onEvent(JSON.parse(body) as LiveEvent);
                client.subscribe(`/topic/campaigns/${campaignId}/live`, frame => deliver(frame.body));
                client.subscribe("/user/queue/live", frame => deliver(frame.body));
                setConnection("connected");
                handlers.current.onConnect();
            },
            onWebSocketClose: () => setConnection("disconnected"),
            onStompError: () => setConnection("disconnected")
        });

        client.activate();
        return () => {
            void client.deactivate();
        };
    }, [campaignId, enabled]);

    return connection;
}
