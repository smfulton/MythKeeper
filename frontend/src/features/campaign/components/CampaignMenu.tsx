import { useEffect, useRef } from "react";
import {
    BookText, CalendarDays, Castle, Coins, Compass, Handshake, Home, Map, NotebookPen, Radio, ScrollText, Settings2, ShieldUser, TrendingUp, UserRound, Users
} from "lucide-react";
import { NavLink, useLocation } from "react-router-dom";

import { menuLink } from "../../../components/layout/menuLink";
import { canManageCampaign, type CampaignResponse } from "../types/campaign";
import { sectionPath } from "../utils/campaignPaths";
import { groupedSections, type SectionPath } from "../utils/campaignSections";

const ICONS: Record<SectionPath, typeof Home> = {
    "": Home,
    live: Radio,
    schedule: CalendarDays,
    sessions: BookText,
    characters: Users,
    loot: Coins,
    advancement: TrendingUp,
    journals: NotebookPen,
    quests: Compass,
    npcs: UserRound,
    locations: Castle,
    handouts: ScrollText,
    maps: Map,
    "session-zero": Handshake,
    members: ShieldUser,
    settings: Settings2
};

/** The open campaign's pages, below the main menu. */
export default function CampaignMenu({ campaign, collapsed }: { campaign: CampaignResponse; collapsed: boolean }) {
    const { pathname } = useLocation();
    const list = useRef<HTMLElement>(null);

    // On a low screen the menu scrolls: the page I am on stays in sight.
    useEffect(() => {
        list.current?.querySelector("[aria-current=page]")?.scrollIntoView({ block: "nearest" });
    }, [pathname]);

    return (
        <nav ref={list} aria-label={campaign.name} className="border-t border-zinc-200 p-3 dark:border-zinc-800">
            {!collapsed && (
                <p className="truncate px-3 pb-1 text-sm font-semibold text-zinc-900 dark:text-zinc-100" title={campaign.name}>{campaign.name}</p>
            )}
            {groupedSections(canManageCampaign(campaign.role)).map(group => (
                <div key={group.label} role={group.label ? "group" : undefined} aria-label={group.label || undefined}
                    className={collapsed && group.label ? "mt-2 border-t border-zinc-200 pt-2 dark:border-zinc-800" : ""}>
                    {!collapsed && group.label && (
                        <p aria-hidden="true" className="px-3 pb-0.5 pt-3 text-[11px] font-semibold uppercase tracking-wide text-zinc-500">{group.label}</p>
                    )}
                    {group.sections.map(section => {
                        const Icon = ICONS[section.path];
                        return (
                            <NavLink
                                key={section.path}
                                to={sectionPath(campaign, section.path)}
                                end={section.path === ""}
                                title={collapsed ? section.label : undefined}
                                aria-label={section.label}
                                className={({ isActive }) => menuLink(isActive, "py-1.5")}
                            >
                                <Icon size={18} className="shrink-0" />
                                {!collapsed && <span className="ml-3 truncate">{section.label}</span>}
                            </NavLink>
                        );
                    })}
                </div>
            ))}
        </nav>
    );
}
