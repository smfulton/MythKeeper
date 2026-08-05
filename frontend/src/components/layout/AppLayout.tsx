import { Outlet } from "react-router-dom";
import Sidebar from "./Sidebar";
import Header from "./Header";

export default function AppLayout() {

    return (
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

            <div className="flex flex-1 flex-col">

                <Header />

                <main className="flex-1 overflow-y-auto p-6">

                    <Outlet />

                </main>

            </div>

        </div>
    );
}