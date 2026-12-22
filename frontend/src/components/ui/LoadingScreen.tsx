import type { ReactNode } from "react";

interface Props {
    text?: string;
    children?: ReactNode;
}

export default function LoadingScreen({ text = "Loading MythKeeper...", children }: Props) {

    return (

        <div
            className="
                flex
                min-h-screen
                items-center
                justify-center

                bg-zinc-100

                dark:bg-zinc-950
            "
        >

            <div
                className="
                    flex
                    flex-col
                    items-center
                    gap-4
                "
            >

                <div
                    className="
                        h-12
                        w-12

                        animate-spin

                        rounded-full

                        border-4

                        border-zinc-300

                        border-t-indigo-600

                        dark:border-zinc-700

                        dark:border-t-indigo-400
                    "
                />


                <p
                    role="status"
                    className="
                        text-sm

                        text-zinc-600

                        dark:text-zinc-400
                    "
                >
                    {text}
                </p>

                {children}

            </div>

        </div>

    );

}