import { useEffect, type RefObject } from "react";
import { Link, useLocation } from "react-router-dom";
import { ChevronRight, LogOut, Menu, Moon, Sun, UserCircle } from "lucide-react";
import { useTheme } from "../../theme/ThemeProvider";
import { useAuth } from "../../contexts/AuthContext";
import { usePageTitleOverride } from "../../contexts/PageTitleContext";
import { pageMetaFor } from "./pageTitles";
import NotificationBell from "../../features/notifications/components/NotificationBell";


interface Props {
    menuButton: RefObject<HTMLButtonElement | null>;
    menuOpen: boolean;
    onOpenMenu: () => void;
}


export default function Header({ menuButton, menuOpen, onOpenMenu }: Props) {

    const { theme, toggleTheme } = useTheme();

    const { user, logout } = useAuth();

    const { pathname } = useLocation();
    const meta = pageMetaFor(pathname);
    // A page may name itself (a campaign shows its own name); otherwise the route default.
    const title = usePageTitleOverride() ?? meta.title;

    useEffect(() => {
        document.title = `${title} · MythKeeper`;
    }, [title]);


    return (

        <header
            className="
                flex
                h-16
                shrink-0
                items-center
                justify-between
                gap-2

                border-b
                border-zinc-200

                bg-white

                px-3
                md:px-6

                dark:border-zinc-800
                dark:bg-zinc-900
            "
        >


            {/* The menu, on phones */}

            <button
                ref={menuButton}
                type="button"
                aria-label="Open the menu"
                aria-controls="main-menu"
                aria-expanded={menuOpen}
                onClick={onOpenMenu}
                className="rounded-lg p-2 text-zinc-500 hover:bg-zinc-100 md:hidden dark:hover:bg-zinc-800"
            >
                <Menu size={20} />
            </button>


            {/* Page title */}

            <div className="min-w-0 flex-1">

                {meta.breadcrumbs && (
                    <nav aria-label="Breadcrumb" className="flex items-center gap-1 text-xs text-zinc-500">
                        {meta.breadcrumbs.map(crumb => (
                            <span key={crumb.to} className="flex items-center gap-1">
                                <Link to={crumb.to} className="hover:text-zinc-900 dark:hover:text-zinc-100">
                                    {crumb.label}
                                </Link>
                                <ChevronRight size={12} aria-hidden="true" />
                            </span>
                        ))}
                    </nav>
                )}

                <h2
                    className="
                        truncate
                        text-lg
                        font-semibold

                        text-zinc-900

                        dark:text-zinc-100
                    "
                >
                    {title}
                </h2>

                {meta.subtitle && (
                    <p className="hidden truncate text-xs text-zinc-500 md:block">
                        {meta.subtitle}
                    </p>
                )}

            </div>



            {/* Actions */}

            <div
                className="
                    flex
                    shrink-0
                    items-center
                    gap-1
                    sm:gap-3
                "
            >


                <NotificationBell />

                {/* Theme */}

                <button
                    onClick={toggleTheme}
                    aria-label={theme === "dark" ? "Switch to light mode" : "Switch to dark mode"}
                    className="
                        rounded-lg
                        p-2

                        text-zinc-500

                        hover:bg-zinc-100

                        dark:hover:bg-zinc-800
                    "
                >

                    {
                        theme === "dark"
                            ? <Sun size={20}/>
                            : <Moon size={20}/>
                    }

                </button>



                {/* User */}

                <div
                    className="
                        hidden
                        items-center
                        gap-3
                        sm:flex

                        rounded-lg

                        px-3
                        py-2

                        hover:bg-zinc-100

                        dark:hover:bg-zinc-800
                    "
                >

                    <UserCircle
                        size={28}
                        className="
                            text-zinc-400
                        "
                    />


                    <div
                        className="min-w-0"
                    >

                        <p
                            className="
                                text-sm
                                font-medium

                                text-zinc-900

                                dark:text-zinc-100
                            "
                        >
                            {user?.displayName}
                        </p>


                        <p
                            className="
                                text-xs

                                text-zinc-500
                            "
                        >
                            @{user?.username}
                        </p>

                    </div>


                </div>



                <button
                    onClick={logout}
                    aria-label="Logout"
                    className="
                        rounded-lg
                        p-2
                        sm:px-3

                        text-sm

                        text-zinc-500

                        hover:bg-red-500/10
                        hover:text-red-400
                    "
                >
                    <LogOut size={20} aria-hidden="true" className="sm:hidden" />
                    <span className="hidden sm:inline">Logout</span>
                </button>


            </div>

        </header>

    );
}