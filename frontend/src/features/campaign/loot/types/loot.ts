export interface LootCurrency {
    id: string;
    name: string;
}

/** Only what there is some of. */
export interface LootMoney {
    currencyId: string;
    amount: number;
}

export interface LootItem {
    id: string;
    name: string;
    quantity: number;
    notes: string | null;
    /** Always null for players. */
    gmNotes: string | null;
}

export interface LootContents {
    money: LootMoney[];
    items: LootItem[];
}

export interface LootCarrier extends LootContents {
    id: string;
    name: string;
    /** Null while nobody plays the character. */
    playedBy: string | null;
    mine: boolean;
    /** Whether I may take from and give away what they carry. */
    editable: boolean;
}

/** Prepared by a GM; players don't know it exists. */
export interface LootTreasure extends LootContents {
    id: string;
    name: string;
}

export interface Loot {
    currencies: LootCurrency[];
    stash: LootContents;
    characters: LootCarrier[];
    /** Always empty for players. */
    treasures: LootTreasure[];
    /** Newest first. */
    log: { text: string; at: string }[];
}

/** A character, a treasure, or with neither the stash. */
export interface LootHolder {
    characterId?: string;
    treasureId?: string;
}

/** A place loot can go to, for a menu. */
export interface LootPlace {
    key: string;
    label: string;
    holder: LootHolder;
}

export interface LootItemTexts {
    name: string;
    notes: string;
    gmNotes: string;
}
