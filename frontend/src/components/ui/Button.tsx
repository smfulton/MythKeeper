import type { ButtonHTMLAttributes } from "react";

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
    variant?: "primary" | "secondary" | "danger";
}

const VARIANTS = { primary: "btn-primary", secondary: "btn-secondary", danger: "btn-danger" };

/** The wide button that ends a short form. Elsewhere use the classes: "btn btn-primary". */
export default function Button({ variant = "primary", className = "", ...props }: Props) {
    return <button {...props} className={`btn ${VARIANTS[variant]} w-full py-3 text-base ${className}`} />;
}
