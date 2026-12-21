import { PDFDocument } from "pdf-lib";
import { describe, expect, it } from "vitest";

import migration from "../../../../../../../backend/src/main/resources/db/migration/V25__fifth_edition_play.sql?raw";
import type { SheetDefinition, SheetValues } from "../types/sheet";
import { classAndLevel, features, fitImport, fromDndBeyondPdf, importedValues } from "./dndBeyondPdf";
import { decodePdfText, hexBytes, type PdfField, readPdfFields } from "./pdfFields";

const fifthEdition = JSON.parse(migration.split("$json$")[1]) as SheetDefinition;

/** A made-up character, boxed as D&D Beyond fills the official sheet (its odd spacing in names included). */
const boxes: [number, string, string][] = [
    [1, "CharacterName", "Brindle Ashvale"],
    [1, "CLASS  LEVEL", "Fighter 3 / Rogue 2"],
    [1, "RACE", "Halfling"],
    [1, "BACKGROUND", "Soldier"],
    [1, "EXPERIENCE POINTS", "(Milestone)"],
    [1, "STR", "14"], [1, "DEX", "16"], [1, "DEXmod ", "+3"], [1, "CON", "12"], [1, "INT", "10"], [1, "WIS", "13"], [1, "CHA", "8"],
    [1, "StrProf", "•"], [1, "ST Strength", "+6"], [1, "DexProf", ""], [1, "ST Dexterity", "+4"],
    [1, "ConProf", "•"], [1, "ST Constitution", "+5"], [1, "IntProf", ""], [1, "ST Intelligence", "+1"],
    [1, "WisProf", ""], [1, "ST Wisdom", "+2"], [1, "ChaProf", ""], [1, "ST Charisma", "+0"],
    [1, "StealthProf", "E"], [1, "AthleticsProf", "P"], [1, "SleightOfHandProf", "P"], [1, "PerceptionProf", ""],
    [1, "Defenses", "Resistances - Poison"],
    [1, "AdditionalSenses", ""],
    [1, "Init", "+5"], [1, "AC", "17"], [1, "Speed", "25 ft. (Walking), 20 ft. (Climbing)"],
    [1, "MaxHP", "42"], [1, "TempHP", "--"], [1, "Total", "5d10"],
    [1, "ProficienciesLang", "=== ARMOR === \nLight Armor, Medium Armor \n\n=== WEAPONS === \nMartial Weapons \n\n=== LANGUAGES === \nCommon, Halfling"],
    [1, "Wpn Name", "Shortsword"], [1, "Wpn1 AtkBonus", "+6"], [1, "Wpn1 Damage", "1d6+3 Piercing"], [1, "Wpn Notes 1", "Finesse, Light"],
    [1, "Wpn Name 2", "Shortsword"], [1, "Wpn2 AtkBonus ", "+6"], [1, "Wpn2 Damage ", "1d6+3 Piercing"], [1, "Wpn Notes 2", "Finesse, Light"],
    [1, "Wpn Name 3", "Net"], [1, "Wpn3 AtkBonus  ", "DC 12"], [1, "Wpn3 Damage ", "--"],
    [1, "Inspiration", "Yes"],
    [2, "CharacterName2", "Brindle Ashvale"],
    [2, "FeaturesTraits1", "=== FIGHTER FEATURES === \n\n* Second Wind • PHB-2024 91 \nRegain hit points as a Bonus Action. \n\n   | 2 / Short Rest • Special \n\n* Fighter Subclass • PHB-2024 \n\n   | Battle Master \n\n=== FEATS === \n\n* Lucky • PHB-2024 2"],
    [2, "FeaturesTraits2", "00 \nYou have 3 Luck Points."],
    [2, "GP", "12"], [2, "SP", "4"], [2, "CP", "0"],
    [2, "Eq Name0", "Chain Shirt"], [2, "Eq Qty0", "1"], [2, "Eq Weight0", "20 lb."],
    [2, "Eq Name1", "Rations"], [2, "Eq Qty1", "5"], [2, "Eq Weight1", "--"],
    [2, "Attuned Name1", "Ring of Feather Falling"], [2, "Attuned Qty1", "1"],
    [4, "GENDER", "Male"], [4, "SIZE", "Small"], [4, "AGE", "31"], [4, "HEIGHT", "3’1”"], [4, "ALIGNMENT", "Lawful Neutral"],
    [4, "Backstory", "Grew up behind a bakery."], [4, "Ideals", "Duty"],
    [5, "spellCastingAbility0", "WIS"], [5, "spellSaveDC0", "12"], [5, "spellAtkBonus0", "+4"],
    [5, "spellHeader0", "=== CANTRIPS ==="], [5, "spellSlotHeader0", "(At Will)"],
    [5, "spellPrepared0", "O"], [5, "spellName0", "Guidance"], [5, "spellSource0", "Magic Initiate"],
    [5, "spellCastingTime0", "1A"], [5, "spellDuration0", "Concentration, up to 1 minute"], [5, "spellComponents0", "V,S"],
    [5, "spellHeader1", "=== 1st LEVEL ==="], [5, "spellSlotHeader1", "2 Slots OO"],
    [5, "spellPrepared1", "P"], [5, "spellName1", "Detect Magic [R]"], [5, "spellCastingTime1", "1A"], [5, "spellSaveHit1", "--"],
    [5, "spellNotes1", "1/LR, D: 10m, V/S"],
    [5, "spellName2", "Detect Magic [R]"]
];
const fields: PdfField[] = boxes.map(([page, name, value]) => ({ page, name, value }));

describe("a D&D Beyond character sheet PDF", () => {
    const found = fromDndBeyondPdf(fields)!;
    const values = Object.assign({}, ...found.groups.map(group => group.values)) as SheetValues;

    it("finds the character's name", () => {
        expect(found.name).toBe("Brindle Ashvale");
        expect(found.size).toBe("Small");
    });

    it("splits classes and adds their levels, and takes the subclass from its feature", () => {
        expect(values).toMatchObject({ class: "Fighter / Rogue", level: 5, subclass: "Battle Master", race: "Halfling" });
        expect(values.xp).toBeUndefined();
        expect(classAndLevel("Wizard 9")).toEqual({ className: "Wizard", level: 9 });
        expect(classAndLevel("Commoner")).toEqual({ className: "Commoner", level: null });
    });

    it("takes ability scores, saves and skills, with a bonus every save has", () => {
        expect(values).toMatchObject({ str: 14, dex: 16, cha: 8, str_save: "proficient", dex_save: "none", con_save: "proficient" });
        expect(values).toMatchObject({ stealth: "expertise", athletics: "proficient", sleight_of_hand: "proficient", perception: "none" });
        // Strength +2 and proficiency +3 make +5: the sheet shows +6.
        expect(values.save_bonus).toBe(1);
    });

    it("works the armor and initiative back from the totals", () => {
        expect(values).toMatchObject({ armor: 14, initiative_bonus: 2, speed: 25, other_speeds: "20 ft. (Climbing)" });
        expect(values).toMatchObject({ hp: { current: 42, max: 42 }, hit_dice: { current: 5 }, hit_die: "d10", inspiration: true });
        expect(values.temp_hp).toBeUndefined();
    });

    it("sorts the training and languages", () => {
        expect(values).toMatchObject({
            resistances: "Poison",
            languages: "Common, Halfling",
            proficiencies: "Armor: Light Armor, Medium Armor\nWeapons: Martial Weapons"
        });
        expect(values.senses).toBeUndefined();
    });

    it("takes each attack once, a saving throw's DC as a note", () => {
        expect(values.attacks).toEqual([
            { name: "Shortsword", to_hit: 6, damage: "1d6+3", type: "Piercing", notes: "Finesse, Light" },
            { name: "Net", notes: "DC 12" }
        ]);
    });

    it("takes the spells under their levels, with slots and the casting ability", () => {
        expect(values).toMatchObject({ spell_ability: "wis", slots_1: { current: 2, max: 2 } });
        // DC 8 + 3 + 1 and attack 3 + 1: nothing to add.
        expect(values.spell_dc_bonus).toBeUndefined();
        expect(values.spells).toEqual([
            { level: 0, name: "Guidance", prepared: true, time: "Action", components: "V, S", duration: "Up to 1 minute", concentration: true, notes: "Magic Initiate" },
            { level: 1, name: "Detect Magic", prepared: true, time: "Action", ritual: true, notes: "1/long rest" }
        ]);
    });

    it("splits the features, joining a word cut between two boxes", () => {
        expect(values.features).toEqual([
            { name: "Second Wind", source: "Fighter", max: 2, left: 2, recovers: "Short rest", notes: "Regain hit points as a Bonus Action." },
            { name: "Fighter Subclass", source: "Fighter", notes: "Battle Master" },
            { name: "Lucky", source: "Feat", notes: "You have 3 Luck Points." }
        ]);
    });

    it("takes the items, the attuned ones marked, and the coins", () => {
        expect(values.inventory).toEqual([
            { name: "Chain Shirt", number: 1, weight: 20 },
            { name: "Rations", number: 5 },
            { name: "Ring of Feather Falling", number: 1, attuned: true }
        ]);
        expect(values).toMatchObject({ gp: 12, sp: 4, cp: 0 });
        expect(values.pp).toBeUndefined();
    });

    it("puts looks and backstory in the description", () => {
        expect(values.description).toBe("Male, age 31, Small, 3’1”\n\nBackstory\nGrew up behind a bakery.");
        expect(values.personality).toBe("Ideals: Duty");
    });

    it("fits the 5th Edition sheet in full", () => {
        const fitting = fitImport(found, fifthEdition);
        expect(fitting.map(group => group.id)).toEqual(found.groups.map(group => group.id));
        expect(fitting.flatMap(group => Object.keys(group.values))).toEqual(found.groups.flatMap(group => Object.keys(group.values)));
    });

    it("is no sheet without ability scores", () => {
        expect(fromDndBeyondPdf([{ page: 1, name: "Name", value: "Form" }])).toBeNull();
    });
});

describe("features", () => {
    it("keeps text before the first entry out", () => {
        expect(features("stray\n* Rage • PHB\n| 3 / Long Rest")).toEqual([{ name: "Rage", max: 3, left: 3, recovers: "Long rest" }]);
    });
});

describe("importing over a sheet", () => {
    it("replaces values but keeps current hit points, slots and hit dice", () => {
        const current: SheetValues = { str: 10, hp: { current: 12, max: 30 }, slots_1: { current: 4, max: 4 }, hit_dice: { current: 2 } };
        const { values, shown } = importedValues(current, [{
            id: "x", label: "", summary: "",
            values: { str: 14, hp: { current: 42, max: 42 }, slots_1: { current: 2, max: 2 }, hit_dice: { current: 5 }, gp: 3 }
        }]);
        expect(values).toEqual({ str: 14, hp: { current: 12, max: 42 }, slots_1: { current: 2, max: 2 }, hit_dice: { current: 2 }, gp: 3 });
        expect(shown).toEqual({ ...current, gp: null });
    });
});

describe("reading a PDF's boxes", () => {
    it("reads the boxes of a fillable PDF", async () => {
        const document = await PDFDocument.create();
        const page = document.addPage();
        const form = document.getForm();
        const name = form.createTextField("CharacterName");
        name.setText("Brindle");
        name.addToPage(page);
        const strength = form.createTextField("STR");
        strength.setText("14");
        strength.addToPage(page, { y: 100 });
        const bytes = await document.save();

        const read = await readPdfFields(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer);
        expect(read).toEqual([{ page: 1, name: "CharacterName", value: "Brindle" }, { page: 1, name: "STR", value: "14" }]);
    });

    it("decodes the encodings sheets use", () => {
        expect(decodePdfText(new Uint8Array([0x95, 0x20, 0x35, 0x92, 0x37, 0x94]))).toBe("• 5’7”");
        expect(decodePdfText(new Uint8Array([0xfe, 0xff, 0x00, 0x51, 0x00, 0xe9]))).toBe("Qé");
        expect(decodePdfText(hexBytes("FEFF0054\n0061"))).toBe("Ta");
    });
});
