import { Moon, Sun, UserCircle } from "lucide-react";
import { useTheme } from "../../theme/ThemeProvider";
import { useAuth } from "../../contexts/AuthContext";


export default function Header() {

    const { theme, toggleTheme } = useTheme();

    const { user, logout } = useAuth();


    return (

        <header
            className="
                flex
                h-16
                items-center
                justify-between

                border-b
                border-zinc-200

                bg-white

                px-6

                dark:border-zinc-800
                dark:bg-zinc-900
            "
        >


            {/* Page title */}

            <div>

                <h2
                    className="
                        text-lg
                        font-semibold

                        text-zinc-900

                        dark:text-zinc-100
                    "
                >
                    Dashboard
                </h2>


                <p
                    className="
                        text-xs

                        text-zinc-500
                    "
                >
                    Welcome back to MythKeeper
                </p>

            </div>



            {/* Actions */}

            <div
                className="
                    flex
                    items-center
                    gap-3
                "
            >


                {/* Theme */}

                <button
                    onClick={toggleTheme}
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
                        flex
                        items-center
                        gap-3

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
                        className="
                            hidden
                            sm:block
                        "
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
                    className="
                        rounded-lg
                        px-3
                        py-2

                        text-sm

                        text-zinc-500

                        hover:bg-red-500/10
                        hover:text-red-400
                    "
                >
                    Logout
                </button>


            </div>

        </header>

    );
}