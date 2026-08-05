import { NavLink } from "react-router-dom";
import type { LucideIcon } from "lucide-react";

interface SidebarItemProps {
    label: string;
    icon: LucideIcon;
    path: string;
    collapsed: boolean;
}

export default function SidebarItem({
    label,
    icon: Icon,
    path,
    collapsed
}: SidebarItemProps) {

    return (
        <NavLink
            to={path}
            className={({isActive}) =>
                `
                flex items-center gap-3 rounded-lg px-3 py-2
                transition-colors
                ${
                    isActive
                    ? "bg-indigo-600 text-white"
                    : "text-zinc-400 hover:bg-zinc-800 hover:text-white"
                }
                `
            }
        >

            <Icon size={20}/>

            {!collapsed && (
                <span>
                    {label}
                </span>
            )}

        </NavLink>
    );
}