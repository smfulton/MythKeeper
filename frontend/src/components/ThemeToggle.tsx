import { Moon, Sun } from "lucide-react";
import { useTheme } from "../theme/ThemeProvider";


export default function ThemeToggle() {

    const {
        theme,
        toggleTheme
    } = useTheme();


    return (
        <button
            type="button"
            onClick={toggleTheme}
            aria-label="Toggle theme"
            className="
                flex
                h-10
                w-10
                items-center
                justify-center

                rounded-lg

                border

                border-zinc-200
                bg-white

                text-zinc-600

                shadow-sm

                transition-colors
                duration-300

                hover:bg-zinc-100

                dark:border-zinc-700
                dark:bg-zinc-900

                dark:text-zinc-300

                dark:hover:bg-zinc-800
            "
        >

            {
                theme === "dark"
                    ? (
                        <Sun
                            size={20}
                        />
                    )
                    : (
                        <Moon
                            size={20}
                        />
                    )
            }

        </button>
    );
}