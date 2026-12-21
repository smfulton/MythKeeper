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
    Activity
} from "lucide-react";

import { useEffect, useState } from "react";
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


export default function Sidebar() {

    // Whoever runs the server gets one more entry.
    const username = useAuth().user?.username;
    const [adminName, setAdminName] = useState<string | null>(null);

    useEffect(() => {
        if (username) {
            amIAdmin().then(admin => setAdminName(admin ? username : null), () => {});
        }
    }, [username]);

    const items = username && adminName === username ? [...menuItems, adminItem] : menuItems;

    // Start narrow on phones, so pages (the live tabletop above all) get the width.
    const { pathname } = useLocation();

    const [collapsed, setCollapsed] =
        useState(() => window.innerWidth < 768);


    return (

        <aside
            className={`
                ${collapsed ? "w-20" : "w-72"}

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
                    onClick={() =>
                        setCollapsed(!collapsed)
                    }
                    className="
                        rounded
                        p-2
                        hover:bg-zinc-800
                    "
                >

                    {collapsed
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

    );
}