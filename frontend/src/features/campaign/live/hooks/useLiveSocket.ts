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
    return useSocket(signedIn, `/topic/campaigns/${campaignId}/live`, onEvent, onConnect, enabled);
}

/**
 * The same for a table screen, which has a queue of its own and no sign-in. `authorization` must not change per
 * render. `onLost` runs whenever the connection closes or can't be made.
 */
export function useScreenSocket(
    authorization: () => Promise<string>,
    onEvent: (event: LiveEvent) => void,
    onConnect: () => void,
    onLost: () => void,
    enabled: boolean
): LiveConnection {
    return useSocket(authorization, null, onEvent, onConnect, enabled, onLost);
}

/**
 * A token good for at least another minute, renewed if needed: the server only checks it on CONNECT,
 * so an open connection outlives it, but every reconnect needs a live one.
 */
const signedIn = async () => `Bearer ${(await getFreshToken()) ?? ""}`;

function useSocket(
    authorization: () => Promise<string>,
    topic: string | null,
    onEvent: (event: LiveEvent) => void,
    onConnect: () => void,
    enabled: boolean,
    onLost?: () => void
): LiveConnection {
    const [connection, setConnection] = useState<LiveConnection>("connecting");

    // Keep the newest callbacks without reconnecting when they change.
    const handlers = useRef({ onEvent, onConnect, onLost });
    useEffect(() => {
        handlers.current = { onEvent, onConnect, onLost };
    });

    useEffect(() => {
        if (!enabled) {
            return;
        }
        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 3000,
            beforeConnect: async () => {
                client.connectHeaders = { Authorization: await authorization() };
            },
            onConnect: () => {
                const deliver = (body: string) => handlers.current.onEvent(JSON.parse(body) as LiveEvent);
                if (topic) {
                    client.subscribe(topic, frame => deliver(frame.body));
                }
                client.subscribe("/user/queue/live", frame => deliver(frame.body));
                setConnection("connected");
                handlers.current.onConnect();
            },
            onWebSocketClose: () => {
                setConnection("disconnected");
                handlers.current.onLost?.();
            },
            onStompError: () => setConnection("disconnected")
        });

        client.activate();
        return () => {
            void client.deactivate();
        };
    }, [authorization, topic, enabled]);

    return connection;
}
