import { Outlet } from "react-router-dom";
import { Shield } from "lucide-react";
import ThemeToggle from "../ThemeToggle";
import LegalLinks from "../../features/legal/components/LegalLinks";


export default function AuthLayout() {

    return (

        <div
            className="
                flex
                min-h-screen

                items-center
                justify-center

                bg-zinc-100

                px-4

                transition-colors
                duration-300

                dark:bg-zinc-950
            "
        >

            {/* Theme toggle */}

            <div
                className="
                    fixed
                    right-6
                    top-6
                "
            >
                <ThemeToggle />
            </div>



            <div
                className="
                    w-full
                    max-w-md

                    rounded-2xl

                    border

                    border-zinc-200

                    bg-white

                    p-8

                    shadow-xl

                    transition-colors
                    duration-300

                    dark:border-zinc-800
                    dark:bg-zinc-900
                "
            >


                {/* Branding */}

                <div
                    className="
                        mb-8
                        text-center
                    "
                >

                    <div
                        className="
                            mx-auto
                            mb-4

                            flex
                            h-14
                            w-14

                            items-center
                            justify-center

                            rounded-xl

                            bg-indigo-600

                            text-white

                            shadow-lg
                        "
                    >

                        <Shield size={28}/>

                    </div>


                    <h1
                        className="
                            text-2xl
                            font-bold

                            text-zinc-900

                            dark:text-zinc-100
                        "
                    >
                        MythKeeper
                    </h1>


                    <p
                        className="
                            text-sm

                            text-zinc-500
                        "
                    >
                        Your tabletop campaign manager
                    </p>

                </div>


                <Outlet />


                <LegalLinks className="mt-8 justify-center" />

            </div>

        </div>

    );

}