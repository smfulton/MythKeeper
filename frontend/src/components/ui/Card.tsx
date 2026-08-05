import React from "react";


interface CardProps
    extends React.HTMLAttributes<HTMLDivElement> {

    children: React.ReactNode;

}


export default function Card({
    children,
    className = "",
    ...props
}: CardProps) {


    return (

        <div
            {...props}
            className={`
                rounded-xl

                border

                border-zinc-200

                bg-white

                p-6

                shadow-sm

                transition-colors

                dark:border-zinc-800
                dark:bg-zinc-900

                ${className}
            `}
        >

            {children}

        </div>

    );

}