import type { SheetField, SheetRow } from "./sheet";

/** A number with what the sheet calls it; null while the sheet has none. */
export interface SheetAmount {
    label: string;
    value: number | null;
}

export interface PartyHp {
    field: SheetField;
    /** Null while it isn't filled in. */
    current: number | null;
    max: number | null;
    /** What losses come out of first, such as temporary hit points. */
    buffer: SheetAmount | null;
}

export interface PartyConditions {
    field: SheetField;
    /** The column with what a condition is called. */
    name: string;
    /** The column with the rounds left; null when the sheet has none. */
    rounds: string | null;
    rows: SheetRow[];
}

/**
 * A character this user may change, as its template's roles describe it. See "5.5 Token link and party
 * view: details" in docs/FEATURE_MAP.md. What the template has no role for is null.
 */
export interface PartyMember {
    characterId: string;
    characterName: string;
    campaignId: string;
    template: { id: string; name: string; version: number };
    summary: string | null;
    defense: SheetAmount | null;
    hp: PartyHp | null;
    conditions: PartyConditions | null;
    rests: { key: string; label: string }[];
}
