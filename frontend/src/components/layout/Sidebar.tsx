import {
    LayoutDashboard,
    Users,
    BookOpen,
    Settings,
    ChevronLeft,
    ChevronRight,
    Activity,
    X
} from "lucide-react";

import { useEffect, useRef, useState, type MouseEvent } from "react";
import { NavLink, useLocation } from "react-router-dom";
import { menuLink } from "./menuLink";
import { useAuth } from "../../contexts/AuthContext";
import { amIAdmin } from "../../features/admin/services/adminApi";
import { useMenuCampaign } from "../../contexts/CampaignMenuContext";
import CampaignMenu from "../../features/campaign/components/CampaignMenu";
import LegalLinks from "../../features/legal/components/LegalLinks";


interface MenuItem {
    name: string;
    icon: typeof LayoutDashboard;
    path: string;
}

const menuItems: MenuItem[] = [
    {
        name: "Dashboard",
        icon: LayoutDashboard,
        path: "/dashboard"
    },
    {
        name: "My characters",
        icon: Users,
        path: "/characters"
    },
    {
        name: "Campaigns",
        icon: BookOpen,
        path: "/campaigns"
    },
    {
        name: "Settings",
        icon: Settings,
        path: "/settings"
    }
];


const adminItem: MenuItem = {
    name: "Server status",
    icon: Activity,
    path: "/admin"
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

    // In a campaign, its pages come below.
    const { pathname } = useLocation();
    const campaign = useMenuCampaign(/^\/c\/([^/]+)/.exec(pathname)?.[1]);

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
                    border-zinc-200
                    dark:border-zinc-800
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
                        hover:bg-zinc-100
                        dark:hover:bg-zinc-800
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
            <div className="min-h-0 flex-1 overflow-y-auto">
                <nav aria-label="Main" className={`p-3 ${campaign ? "" : "space-y-1"}`}>
                    {items.map(({ name, icon: Icon, path }) => (
                        <NavLink
                            key={name}
                            to={path}
                            title={collapsed ? name : undefined}
                            aria-label={name}
                            className={({ isActive }) => menuLink(isActive, campaign ? "py-1.5" : "py-2")}
                        >
                            <Icon size={20} className="shrink-0" />
                            {!collapsed && <span className="ml-3">{name}</span>}
                        </NavLink>
                    ))}
                </nav>

                {campaign && <CampaignMenu campaign={campaign} collapsed={collapsed} />}
            </div>


            {/* Footer */}
            <div
                className="
                    border-t
                    border-zinc-200
                    dark:border-zinc-800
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