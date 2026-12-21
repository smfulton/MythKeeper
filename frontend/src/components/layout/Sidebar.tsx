import {
    LayoutDashboard,
    Users,
    BookOpen,
    Map,
    ScrollText,
    Package,
    Settings,
    ChevronLeft,
    ChevronRight,
    Activity,
    X
} from "lucide-react";

import { useEffect, useRef, useState, type MouseEvent } from "react";
import { NavLink, useLocation } from "react-router-dom";
import { useAuth } from "../../contexts/AuthContext";
import { amIAdmin } from "../../features/admin/services/adminApi";
import LegalLinks from "../../features/legal/components/LegalLinks";


interface MenuItem {
    name: string;
    icon: typeof LayoutDashboard;
    path: string;
    /** Other pages that belong to this entry, by the start of their address. */
    alsoActiveFor?: string;
    /** False until the page exists; rendered as a disabled "Soon" entry. */
    ready: boolean;
}

const menuItems: MenuItem[] = [
    {
        name: "Dashboard",
        icon: LayoutDashboard,
        path: "/dashboard",
        ready: true
    },
    {
        name: "Characters",
        icon: Users,
        path: "/characters",
        ready: true
    },
    {
        name: "Campaigns",
        icon: BookOpen,
        path: "/campaigns",
        alsoActiveFor: "/c/",
        ready: true
    },
    {
        name: "Locations",
        icon: Map,
        path: "/locations",
        ready: false
    },
    {
        name: "Sessions",
        icon: ScrollText,
        path: "/sessions",
        ready: false
    },
    {
        name: "Items",
        icon: Package,
        path: "/items",
        ready: false
    },
    {
        name: "Settings",
        icon: Settings,
        path: "/settings",
        ready: true
    }
];


const adminItem: MenuItem = {
    name: "Server status",
    icon: Activity,
    path: "/admin",
    ready: true
};


interface Props {
    /** On phones, where it lies over the page and is closed until asked for. */
    open: boolean;
    onClose: () => void;
}


export default function Sidebar({ open, onClose }: Props) {

    // Whoever runs the server gets one more entry.
    const username = useAuth().user?.username;
    const [adminName, setAdminName] = useState<string | null>(null);

    useEffect(() => {
        if (username) {
            amIAdmin().then(admin => setAdminName(admin ? username : null), () => {});
        }
    }, [username]);

    const items = username && adminName === username ? [...menuItems, adminItem] : menuItems;

    const { pathname } = useLocation();

    // Start narrow on tablets, so pages (the live tabletop above all) get the width.
    const [narrow, setNarrow] =
        useState(() => window.innerWidth < 1024);

    // Over the page there is room for the names.
    const collapsed = narrow && !open;

    const toggle = useRef<HTMLButtonElement>(null);

    useEffect(() => {
        if (!open) {
            return;
        }
        toggle.current?.focus();
        const onKey = (event: KeyboardEvent) => {
            if (event.key === "Escape") {
                onClose();
            }
        };
        window.addEventListener("keydown", onKey);
        return () => window.removeEventListener("keydown", onKey);
    }, [open, onClose]);

    /** Any link in it leads to another page, which the open menu would cover. */
    function closeAfterLink(event: MouseEvent) {
        if (open && (event.target as Element).closest("a")) {
            onClose();
        }
    }


    return (

        <>

        {open && (
            <div aria-hidden="true" onClick={onClose} className="fixed inset-0 z-40 bg-black/50 md:hidden" />
        )}

        <aside
            id="main-menu"
            onClick={closeAfterLink}
            className={`
                fixed inset-y-0 left-0 z-50 w-72 max-w-[85vw]
                ${open ? "translate-x-0" : "invisible -translate-x-full"}

                md:visible md:static md:z-auto md:max-w-none md:shrink-0 md:translate-x-0
                ${collapsed ? "md:w-20" : "md:w-72"}

                flex
                flex-col

                border-r

                border-zinc-200
                bg-white

                dark:border-zinc-800
                dark:bg-zinc-950

                transition-all
                duration-300
            `}
        >

            {/* Header */}
            <div
                className="
                    flex
                    h-16
                    items-center
                    justify-between
                    border-b
                    border-zinc-800
                    px-4
                "
            >

                {!collapsed && (

                    <h1
                        className="
                            text-lg
                            font-semibold
                        "
                    >
                        MythKeeper
                    </h1>

                )}


                <button
                    ref={toggle}
                    type="button"
                    aria-label={open ? "Close the menu" : collapsed ? "Widen the menu" : "Narrow the menu"}
                    onClick={() => open ? onClose() : setNarrow(!narrow)}
                    className="
                        rounded
                        p-2
                        hover:bg-zinc-800
                    "
                >

                    {open
                        ? <X size={18}/>
                        : collapsed
                        ? <ChevronRight size={18}/>
                        : <ChevronLeft size={18}/>
                    }

                </button>

            </div>


            {/* Navigation */}
            <nav
                className="
                    flex-1
                    space-y-1
                    p-3
                "
            >

                {items.map((item) => {

                    const Icon = item.icon;

                    if (!item.ready) {
                        return (
                            <div
                                key={item.name}
                                title={`${item.name}: coming soon`}
                                aria-disabled="true"
                                className="flex w-full cursor-not-allowed items-center rounded-lg px-3 py-2 text-sm text-zinc-400 opacity-60 dark:text-zinc-600"
                            >
                                <Icon size={20}/>
                                {!collapsed && (
                                    <span className="ml-3 flex-1">{item.name}</span>
                                )}
                                {!collapsed && (
                                    <span className="text-[10px] uppercase tracking-wide">Soon</span>
                                )}
                            </div>
                        );
                    }


                    return (

                        <NavLink
                            key={item.name}
                            to={item.path}
                            title={collapsed ? item.name : undefined}
                            aria-label={item.name}
                            className={({ isActive }) => `

                                flex
                                w-full
                                items-center
                                rounded-lg
                                px-3
                                py-2
                                text-sm
                                transition

                                ${
                                    isActive || (item.alsoActiveFor && pathname.startsWith(item.alsoActiveFor))
                                        ? "bg-zinc-800 text-zinc-100"
                                        : `
                                            text-zinc-400
                                            hover:bg-zinc-800
                                            hover:text-zinc-100
                                        `
                                }

                            `}
                        >

                            <Icon size={20}/>


                            {!collapsed && (

                                <span
                                    className="
                                        ml-3
                                    "
                                >
                                    {item.name}
                                </span>

                            )}

                        </NavLink>

                    );

                })}

            </nav>


            {/* Footer */}
            <div
                className="
                    border-t
                    border-zinc-800
                    p-3
                "
            >

                {!collapsed && (

                    <p
                        className="
                            text-xs
                            text-zinc-500
                        "
                    >
                        MythKeeper v0.1
                    </p>

                )}

                {!collapsed && (

                    <LegalLinks className="mt-1" />

                )}

            </div>


        </aside>

        </>

    );
}