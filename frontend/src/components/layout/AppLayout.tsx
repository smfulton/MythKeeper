import { Outlet, useLocation } from "react-router-dom";
import Sidebar from "./Sidebar";
import Header from "./Header";
import ErrorBoundary from "../../errors/ErrorBoundary";
import { PageTitleProvider } from "../../contexts/PageTitleContext";

export default function AppLayout() {
    const { pathname } = useLocation();

    return (
        <PageTitleProvider>
            <div
                className="
                    flex
                    h-screen
                    min-w-0

                    bg-zinc-100
                    text-zinc-900

                    dark:bg-zinc-950
                    dark:text-zinc-100
                "
            >

            <Sidebar />

            <div className="flex min-w-0 flex-1 flex-col">

                <Header />

                <main className="flex-1 overflow-y-auto p-6">

                    {/* The menu stays, and another page works again. */}
                    <ErrorBoundary resetKey={pathname}>
                        <Outlet />
                    </ErrorBoundary>

                </main>

            </div>

        </div>
        </PageTitleProvider>
    );
}
