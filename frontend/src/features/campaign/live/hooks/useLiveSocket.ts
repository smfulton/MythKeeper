import { useEffect, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";

import { TOKEN_STORAGE_KEY, WS_URL } from "../../../../api/client";

import type { LiveEvent } from "../types/live";

export type LiveConnection = "connecting" | "connected" | "disconnected";

/**
 * Listens to a campaign's live events: the table topic plus this user's own queue
 * (GM-only and private messages). Reconnects on its own; `onConnect` runs on every
 * (re)connect, so the caller can reload anything missed while offline.
 */
export function useLiveSocket(
    campaignId: number,
    onEvent: (event: LiveEvent) => void,
    onConnect: () => void
): LiveConnection {
    const [connection, setConnection] = useState<LiveConnection>("connecting");

    // Keep the newest callbacks without reconnecting when they change.
    const handlers = useRef({ onEvent, onConnect });
    useEffect(() => {
        handlers.current = { onEvent, onConnect };
    });

    useEffect(() => {
        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 3000,
            beforeConnect: async () => {
                // Read the token fresh each time: it may have changed since the last try.
                client.connectHeaders = { Authorization: `Bearer ${localStorage.getItem(TOKEN_STORAGE_KEY) ?? ""}` };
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
    }, [campaignId]);

    return connection;
}
