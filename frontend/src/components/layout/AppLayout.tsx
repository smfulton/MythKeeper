import { useCallback, useRef, useState } from "react";
import { Outlet, useLocation } from "react-router-dom";
import Sidebar from "./Sidebar";
import Header from "./Header";
import ErrorBoundary from "../../errors/ErrorBoundary";
import { PageTitleProvider } from "../../contexts/PageTitleContext";
import { CampaignMenuProvider } from "../../contexts/CampaignMenuContext";

export default function AppLayout() {
    const { pathname } = useLocation();

    // Phones only: the menu slides over the page. Wider screens always show it.
    const [menuOpen, setMenuOpen] = useState(false);
    const menuButton = useRef<HTMLButtonElement>(null);

    const closeMenu = useCallback(() => {
        setMenuOpen(false);
        menuButton.current?.focus();
    }, []);

    return (
        <PageTitleProvider>
        <CampaignMenuProvider>
            <div
                className="
                    flex
                    h-screen
                    min-w-0

                    bg-zinc-100
                    text-zinc-900

                    dark:bg-zinc-950
                    dark:text-zinc-100
                    dark:scheme-dark
                "
            >

            <Sidebar open={menuOpen} onClose={closeMenu} />

            <div className="flex min-w-0 flex-1 flex-col">

                <Header menuButton={menuButton} menuOpen={menuOpen} onOpenMenu={() => setMenuOpen(true)} />

                <main className="flex-1 overflow-y-auto p-6">

                    {/* The menu stays, and another page works again. */}
                    <ErrorBoundary resetKey={pathname}>
                        <Outlet />
                    </ErrorBoundary>

                </main>

            </div>

        </div>
        </CampaignMenuProvider>
        </PageTitleProvider>
    );
}
