import type { SearchResultKind } from "../search/types/search";
import type { SectionPath } from "./campaignSections";

/** The part of a campaign's link that names an item, for each kind of item. */
const SECTIONS: Record<SearchResultKind, SectionPath> = {
    SESSION: "sessions",
    QUEST: "quests",
    NPC: "npcs",
    LOCATION: "locations",
    CHARACTER: "characters"
};

const MAX_SLUG_LENGTH = 60;

/** "Curse of the Hollow King!" → "curse-of-the-hollow-king". Only there to make links readable. */
export function slugify(name: string): string {
    const slug = name
        .normalize("NFKD")
        .replace(/[\u0300-\u036f]/g, "")
        .toLowerCase()
        .replace(/['’]/g, "")
        .replace(/[^a-z0-9]+/g, "-")
        .slice(0, MAX_SLUG_LENGTH)
        .replace(/^-+|-+$/g, "");
    return slug || "campaign";
}

/** A campaign's first page, the overview. The app finds the campaign by its id and ignores the name in the link. */
export function campaignPath(campaign: { id: string; name: string }): string {
    return `/c/${campaign.id}/${slugify(campaign.name)}`;
}

/** One of the campaign's pages. */
export function sectionPath(campaign: { id: string; name: string }, section: SectionPath): string {
    return section === "" ? campaignPath(campaign) : `${campaignPath(campaign)}/${section}`;
}

export function livePath(campaign: { id: string; name: string }): string {
    return `${campaignPath(campaign)}/live`;
}

/** A link straight to one item on its page. */
export function itemPath(campaign: { id: string; name: string }, kind: SearchResultKind, itemId: string): string {
    return `${campaignPath(campaign)}/${SECTIONS[kind]}/${itemId}`;
}

/** A character's sheet. */
export function sheetPath(campaign: { id: string; name: string }, characterId: string): string {
    return `${itemPath(campaign, "CHARACTER", characterId)}/sheet`;
}

/** The kind of item a link's section stands for, or null for an unknown one. */
export function kindOfSection(section: string | undefined): SearchResultKind | null {
    const entry = Object.entries(SECTIONS).find(([, name]) => name === section);
    return entry ? (entry[0] as SearchResultKind) : null;
}

/** The same page of the campaign with the right name in the link: /c/{id}/{slug}/... */
export function withSlug(pathname: string, name: string): string {
    const [, prefix, id, , ...rest] = pathname.split("/");
    return ["", prefix, id, slugify(name), ...rest.filter(part => part !== "")].join("/");
}

export function printPath(campaign: { id: string; name: string }): string {
    return `${campaignPath(campaign)}/print`;
}
