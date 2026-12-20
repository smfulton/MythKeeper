import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Bell } from "lucide-react";

import { useNotifications } from "../hooks/useNotifications";
import { ago, linkOf, textOf } from "../utils/notifications";

/** The bell in the header with the number of unread notifications, and the list behind it. */
export default function NotificationBell() {
    const { list, reload, read } = useNotifications();
    // When the list was opened, which is also what "ago" counts from; null while it is closed.
    const [openedAt, setOpenedAt] = useState<number | null>(null);
    const box = useRef<HTMLDivElement>(null);
    const button = useRef<HTMLButtonElement>(null);
    const open = openedAt !== null;

    useEffect(() => {
        if (!open) {
            return;
        }
        const onPointer = (event: PointerEvent) => {
            if (!box.current?.contains(event.target as Node)) {
                setOpenedAt(null);
            }
        };
        const onKey = (event: KeyboardEvent) => {
            if (event.key === "Escape") {
                setOpenedAt(null);
                button.current?.focus();
            }
        };
        document.addEventListener("pointerdown", onPointer);
        document.addEventListener("keydown", onKey);
        return () => {
            document.removeEventListener("pointerdown", onPointer);
            document.removeEventListener("keydown", onKey);
        };
    }, [open]);

    function toggle() {
        if (!open) {
            reload();
        }
        setOpenedAt(open ? null : Date.now());
    }

    const label = list.unread === 0 ? "Notifications" : `Notifications, ${list.unread} unread`;

    return (
        <div ref={box} className="relative">
            <button
                ref={button}
                type="button"
                onClick={toggle}
                aria-label={label}
                title={label}
                aria-expanded={open}
                className="relative rounded-lg p-2 text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-800"
            >
                <Bell size={20} aria-hidden="true" />
                {list.unread > 0 && (
                    <span
                        aria-hidden="true"
                        className="absolute -right-0.5 -top-0.5 min-w-4 rounded-full bg-red-600 px-1 text-center text-[10px] font-semibold leading-4 text-white"
                    >
                        {list.unread > 99 ? "99+" : list.unread}
                    </span>
                )}
            </button>

            {openedAt !== null && (
                <section
                    aria-label="Notifications"
                    className="
                        fixed inset-x-2 top-16 z-50 flex max-h-[70vh] flex-col rounded-xl border border-zinc-200 bg-white shadow-xl
                        sm:absolute sm:inset-x-auto sm:right-0 sm:top-full sm:mt-2 sm:w-96
                        dark:border-zinc-700 dark:bg-zinc-900
                    "
                >
                    <div className="flex items-center justify-between gap-3 border-b border-zinc-200 px-4 py-3 dark:border-zinc-800">
                        <h3 className="font-semibold text-zinc-900 dark:text-zinc-100">Notifications</h3>
                        {list.unread > 0 && (
                            <button
                                type="button"
                                onClick={() => read(list.notifications.filter(one => !one.read).map(one => one.id))}
                                className="text-xs text-indigo-600 hover:underline dark:text-indigo-400"
                            >
                                Mark all as read
                            </button>
                        )}
                    </div>

                    {list.notifications.length === 0 ? (
                        <p className="px-4 py-8 text-center text-sm text-zinc-500">Nothing new.</p>
                    ) : (
                        <ul className="min-h-0 flex-1 divide-y divide-zinc-200 overflow-y-auto dark:divide-zinc-800">
                            {list.notifications.map(one => (
                                <li key={one.id}>
                                    <Link
                                        to={linkOf(one)}
                                        onClick={() => {
                                            if (!one.read) {
                                                read([one.id]);
                                            }
                                            setOpenedAt(null);
                                        }}
                                        className="flex gap-3 px-4 py-3 hover:bg-zinc-100 dark:hover:bg-zinc-800"
                                    >
                                        <span
                                            className={`mt-1.5 size-2 shrink-0 rounded-full ${one.read ? "" : "bg-indigo-500"}`}
                                            aria-hidden="true"
                                        />
                                        <span className="min-w-0">
                                            {!one.read && <span className="sr-only">Unread: </span>}
                                            <span className={`line-clamp-3 break-words text-sm ${
                                                one.read ? "text-zinc-600 dark:text-zinc-400" : "text-zinc-900 dark:text-zinc-100"
                                            }`}>
                                                {textOf(one)}
                                            </span>
                                            <span className="block truncate text-xs text-zinc-500">
                                                {one.campaignName} · {ago(one.createdAt, openedAt)}
                                            </span>
                                        </span>
                                    </Link>
                                </li>
                            ))}
                        </ul>
                    )}

                    <Link
                        to="/settings"
                        onClick={() => setOpenedAt(null)}
                        className="border-t border-zinc-200 px-4 py-2 text-center text-xs text-zinc-500 hover:text-zinc-900 dark:border-zinc-800 dark:hover:text-zinc-100"
                    >
                        Choose what you get
                    </Link>
                </section>
            )}
        </div>
    );
}
