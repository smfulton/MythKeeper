/** The pages of a campaign, in the menu's order. {@code path} is the part of the link after the campaign's name. */
export const CAMPAIGN_SECTIONS = [
    { path: "", label: "Overview", group: "" },
    { path: "live", label: "Live table", group: "Play" },
    { path: "schedule", label: "Schedule", group: "Play" },
    { path: "sessions", label: "Sessions", group: "Play" },
    { path: "characters", label: "Characters", group: "Party" },
    { path: "loot", label: "Loot", group: "Party" },
    { path: "advancement", label: "Advancement", group: "Party" },
    { path: "journals", label: "Journals", group: "Party" },
    { path: "quests", label: "Quests", group: "World" },
    { path: "npcs", label: "NPCs", group: "World" },
    { path: "locations", label: "Locations", group: "World" },
    { path: "handouts", label: "Handouts", group: "World" },
    { path: "maps", label: "Maps", group: "World", gmOnly: true },
    { path: "session-zero", label: "Session zero", group: "Table" },
    { path: "members", label: "Members", group: "Table" },
    { path: "settings", label: "Campaign settings", group: "Table", gmOnly: true }
] as const;

export type CampaignSection = typeof CAMPAIGN_SECTIONS[number];
export type SectionPath = CampaignSection["path"];

/** What this member gets in the menu: some pages are for GMs only. */
export function sectionsFor(isGm: boolean): CampaignSection[] {
    return CAMPAIGN_SECTIONS.filter(section => isGm || !("gmOnly" in section));
}

/** The page a link's section stands for, or null when there is none (for this member). */
export function findSection(path: string | undefined, isGm: boolean): CampaignSection | null {
    return sectionsFor(isGm).find(section => section.path === (path ?? "")) ?? null;
}

/** The menu's groups, in order, each with its pages. */
export function groupedSections(isGm: boolean): { label: string; sections: CampaignSection[] }[] {
    const groups: { label: string; sections: CampaignSection[] }[] = [];
    for (const section of sectionsFor(isGm)) {
        const last = groups.at(-1);
        if (last?.label === section.group) {
            last.sections.push(section);
        } else {
            groups.push({ label: section.group, sections: [section] });
        }
    }
    return groups;
}
