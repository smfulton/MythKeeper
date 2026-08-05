import React from "react";


interface ButtonProps
    extends React.ButtonHTMLAttributes<HTMLButtonElement> {

    variant?: 
        "primary" |
        "secondary" |
        "danger";

}


export default function Button({
    variant = "primary",
    className = "",
    children,
    ...props
}: ButtonProps) {


    const variants = {

        primary: `
            bg-indigo-600
            text-white

            hover:bg-indigo-500

            dark:bg-indigo-600
            dark:hover:bg-indigo-500
        `,

        secondary: `
            border

            border-zinc-300

            bg-white

            text-zinc-900

            hover:bg-zinc-100

            dark:border-zinc-700
            dark:bg-zinc-900
            dark:text-zinc-100
            dark:hover:bg-zinc-800
        `,

        danger: `
            bg-red-600
            text-white

            hover:bg-red-500
        `
    };


    return (

        <button
            {...props}
            className={`
                w-full

                rounded-lg

                px-4
                py-3

                font-medium

                transition-colors

                disabled:cursor-not-allowed
                disabled:opacity-50

                ${variants[variant]}

                ${className}
            `}
        >

            {children}

        </button>

    );

}