import {
    LayoutDashboard,
    Users,
    BookOpen,
    Map,
    ScrollText,
    Package,
    Settings,
    ChevronLeft,
    ChevronRight
} from "lucide-react";

import { useState } from "react";


const menuItems = [
    {
        name: "Dashboard",
        icon: LayoutDashboard
    },
    {
        name: "Characters",
        icon: Users
    },
    {
        name: "Campaigns",
        icon: BookOpen
    },
    {
        name: "Locations",
        icon: Map
    },
    {
        name: "Sessions",
        icon: ScrollText
    },
    {
        name: "Items",
        icon: Package
    },
    {
        name: "Settings",
        icon: Settings
    }
];


export default function Sidebar() {

    const [collapsed, setCollapsed] = useState(false);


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
                    onClick={() => setCollapsed(!collapsed)}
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

                {menuItems.map((item) => {

                    const Icon = item.icon;

                    return (
                        <button
                            key={item.name}
                            className={`
                                flex
                                w-full
                                items-center
                                rounded-lg
                                px-3
                                py-2
                                text-sm
                                text-zinc-400
                                hover:bg-zinc-800
                                hover:text-zinc-100
                                transition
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

                        </button>
                    );

                })}

            </nav>


            {/* Footer placeholder */}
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
            </div>

        </aside>
    );
}