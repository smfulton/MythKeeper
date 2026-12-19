/** See "5.1 Sheet engine: details" in docs/FEATURE_MAP.md. */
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

export interface UpdateSheetRequest {
    templateId: string;
    templateVersion: number;
    /** Only the changed fields. */
    values: SheetValues;
}
