import { useCallback, useEffect, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";
import { useLocation } from "react-router-dom";

import { getFreshToken, WS_URL } from "../../../api/client";
import { getNotifications, markRead } from "../services/notificationApi";
import type { NotificationList } from "../types/notification";
import { seenAt } from "../utils/notifications";

const EMPTY: NotificationList = { unread: 0, notifications: [] };

export interface Notifications {
    list: NotificationList;
    reload: () => void;
    read: (ids: string[]) => void;
}

/**
 * My notifications, on every page. The server says on a connection of its own that they changed, and nothing
 * more; the list is then loaded again, as it is after a reconnect and when this tab comes back into view.
 * What the live table shows anyway counts as read while that page is in view.
 */
export function useNotifications(): Notifications {
    const [list, setList] = useState<NotificationList>(EMPTY);
    const [visible, setVisible] = useState(() => document.visibilityState === "visible");
    const { pathname } = useLocation();
    // Answers can overtake each other: only the one asked for last counts.
    const latest = useRef(0);

    const take = useCallback((request: Promise<NotificationList>) => {
        const mine = ++latest.current;
        request
            .then(loaded => {
                if (mine === latest.current) {
                    setList(loaded);
                }
            })
            .catch(error => console.warn("Could not load the notifications", error));
    }, []);

    const reload = useCallback(() => take(getNotifications()), [take]);
    const read = useCallback((ids: string[]) => {
        if (ids.length > 0) {
            take(markRead(ids));
        }
    }, [take]);

    useEffect(() => {
        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 5000,
            beforeConnect: async () => {
                client.connectHeaders = { Authorization: `Bearer ${(await getFreshToken()) ?? ""}` };
            },
            onConnect: () => {
                client.subscribe("/user/queue/notifications", reload);
                reload();
            }
        });
        client.activate();
        return () => {
            void client.deactivate();
        };
    }, [reload]);

    useEffect(() => {
        const onVisibility = () => {
            const now = document.visibilityState === "visible";
            setVisible(now);
            if (now) {
                reload();
            }
        };
        document.addEventListener("visibilitychange", onVisibility);
        return () => document.removeEventListener("visibilitychange", onVisibility);
    }, [reload]);

    useEffect(() => {
        if (visible) {
            read(seenAt(pathname, list.notifications));
        }
    }, [visible, pathname, list, read]);

    return { list, reload, read };
}
