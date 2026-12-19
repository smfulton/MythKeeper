import type { DiceRoll, LiveMessageResponse } from "../../../live/types/live";

/** See "5.1 Sheet engine Sheet engine: details" in docs/FEATURE_MAP.md. */
export type FieldType =
    | "NUMBER" | "TEXT" | "LONG_TEXT" | "CHECKBOX" | "ABILITY"
    | "SKILL" | "RESOURCE" | "TRACK" | "LIST" | "CALCULATED";

/** Key, type and label are for every field; the rest depends on the type. */
export interface SheetField {
    key: string;
    type: FieldType;
    label: string;
    profile?: "RACE" | "CLASS" | "LEVEL" | "DESCRIPTION";
    public?: boolean;
    min?: number;
    max?: number;
    decimals?: boolean;
    /** What formulas use while the field is empty; 0 without it. */
    default?: number;
    modifier?: string;
    base?: string;
    ranks?: string;
    maxFormula?: string;
    boxes?: number;
    columns?: SheetColumn[];
    formula?: string;
    /** Shown with its sign: "+3". */
    signed?: boolean;
    /** Offered while typing; any other text is fine too. */
    suggestions?: string[];
    /** What a click on its die rolls. */
    roll?: SheetRoll;
    /** Changed during play without "Edit sheet"; a RESOURCE and a TRACK always are. */
    play?: boolean;
    /** For a RESOURCE: changed by a typed amount, with these words on the buttons. */
    amounts?: { lose: string; gain: string };
}

/** See "5.3 Click to roll: details" in docs/FEATURE_MAP.md. The server does the rolling. */
export interface SheetRoll {
    dice: string;
    label?: string;
    /** For an attack in a list: the column of the damage that follows. */
    damage?: string;
    /** The text field with the dice to choose from. */
    die?: string;
    /** A formula: while it gives 0 this can't be rolled. */
    when?: string;
    /** Also without a live session. */
    anytime?: boolean;
}

export interface SheetColumn {
    key: string;
    type: "NUMBER" | "TEXT" | "LONG_TEXT" | "CHECKBOX";
    label: string;
    min?: number;
    max?: number;
    decimals?: boolean;
    signed?: boolean;
    suggestions?: string[];
    roll?: SheetRoll;
    /** A number that is counted up and down during play. */
    play?: boolean;
    /** The column with the most this one can be. */
    maxColumn?: string;
}

/** Something that gives things back. The server works out what. */
export interface SheetRest {
    key: string;
    label: string;
    /** Fields whose roll is offered with it. */
    rolls?: string[];
}

/** A template to choose. */
export interface SheetTemplateOption {
    id: string;
    name: string;
}

export interface SheetRank {
    key: string;
    label: string;
    bonus?: string;
}

export interface SheetSection {
    key: string;
    label: string;
    fields: SheetField[];
}

export interface SheetDefinition {
    sections: SheetSection[];
    ranks?: Record<string, SheetRank[]>;
    /** The game's rules for rolls: it may have no advantage, or no critical hits. */
    rolls?: {
        /** Sides of the die that advantage rolls twice. */
        advantage?: number;
        critical?: { from: number; damage: "DOUBLE_DICE" };
    };
    rests?: SheetRest[];
}

export interface ResourceValue {
    current?: number | null;
    max?: number | null;
}

export type SheetRow = Record<string, string | number | boolean | null>;

/** Null is an empty field. */
export type SheetValue = string | number | boolean | ResourceValue | SheetRow[] | null;

/** By field key; empty fields may be left out. */
export type SheetValues = Record<string, SheetValue>;

/** What the sheet works out, by name; null where there is no result. */
export type SheetNumbers = Record<string, number | null>;

export interface SheetResponse {
    characterId: string;
    characterName: string;
    campaignId: string;
    campaignName: string;
    summary: string | null;
    template: {
        id: string;
        name: string;
        version: number;
        definition: SheetDefinition;
    };
    values: SheetValues;
    computed: SheetNumbers;
    editable: boolean;
    /** Another player's character: only its public fields are here. */
    partial: boolean;
}

export interface SheetRollRequest {
    templateId: string;
    templateVersion: number;
    field: string;
    column?: string;
    row?: SheetRow;
    die?: string;
    mode: "EVERYONE" | "GM" | "SELF";
    edge: "NONE" | "ADVANTAGE" | "DISADVANTAGE";
    critical: boolean;
}

export interface SheetRollResponse {
    /** As it is in the live chat; null without a live session. */
    message: LiveMessageResponse | null;
    label: string;
    roll: DiceRoll;
    /** An attack that is a critical hit by the template's rule. */
    critical: boolean;
    /** With what the roll changed; null when it changed nothing. */
    sheet: SheetResponse | null;
}

/** One change during play. See "5.4 Play tracking: details" in docs/FEATURE_MAP.md. */
export type SheetPlayAction = { field: string } & (
    | { action: "CHANGE"; amount: number; column?: string; row?: SheetRow }
    | { action: "SET"; value: SheetValue; shown: SheetValue }
    | { action: "ADD_ROW" | "REMOVE_ROW"; row: SheetRow }
);

/** One thing a rest gives back; column and row are for lists. */
export interface SheetRecovery {
    field: string;
    column: string | null;
    row: number | null;
    label: string;
    from: number;
    to: number;
}

export interface UpdateSheetRequest {
    templateId: string;
    templateVersion: number;
    /** Only the changed fields. */
    values: SheetValues;
    /** What those held when they were read, so that nobody else's change is overwritten. */
    shown: SheetValues;
}
