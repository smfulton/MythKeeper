import type { InputHTMLAttributes } from "react";

/** The tall input of a short form. Elsewhere use the class: "field". */
export default function Input({ className = "", ...props }: InputHTMLAttributes<HTMLInputElement>) {
    return <input {...props} className={`field w-full px-4 py-3 ${className}`} />;
}
