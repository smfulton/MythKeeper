import type { ResourceValue, SheetDefinition, SheetRow, SheetValue, SheetValues } from "../types/sheet";
import type { PdfField } from "./pdfFields";

/** A part of an imported sheet that the player can take or leave. */
export interface ImportGroup {
    id: string;
    label: string;
    /** What it holds, in a line: "Str 8 · Dex 13 · …". */
    summary: string;
    values: SheetValues;
}

export interface SheetImport {
    /** The character's name on the PDF. */
    name: string | null;
    /** "Medium", "Small"… */
    size: string | null;
    groups: ImportGroup[];
}

const ABILITIES = ["str", "dex", "con", "int", "wis", "cha"] as const;
type Ability = (typeof ABILITIES)[number];

const SAVES: Record<Ability, [score: string, proficient: string, save: string]> = {
    str: ["str", "strprof", "ststrength"],
    dex: ["dex", "dexprof", "stdexterity"],
    con: ["con", "conprof", "stconstitution"],
    int: ["int", "intprof", "stintelligence"],
    wis: ["wis", "wisprof", "stwisdom"],
    cha: ["cha", "chaprof", "stcharisma"]
};

/** The sheet's skill, and the PDF's box for its proficiency (the box names are the official sheet's). */
const SKILLS: Record<string, string> = {
    acrobatics: "acrobaticsprof",
    animal_handling: "animalhandlingprof",
    arcana: "arcanaprof",
    athletics: "athleticsprof",
    deception: "deceptionprof",
    history: "historyprof",
    insight: "insightprof",
    intimidation: "intimidationprof",
    investigation: "investigationprof",
    medicine: "medicineprof",
    nature: "natureprof",
    perception: "perceptionprof",
    performance: "performanceprof",
    persuasion: "persuasionprof",
    religion: "religionprof",
    sleight_of_hand: "sleightofhandprof",
    stealth: "stealthprof",
    survival: "survivalprof"
};

const RANKS: Record<string, string> = { P: "proficient", E: "expertise", H: "half" };

const CASTING_TIMES: Record<string, string> = {
    "1A": "Action",
    "1BA": "Bonus action",
    "1R": "Reaction",
    "1m": "1 minute",
    "10m": "10 minutes",
    "1h": "1 hour",
    "8h": "8 hours",
    "12h": "12 hours",
    "24h": "24 hours"
};

/** The sheet's plain text fields hold up to this many characters. */
const MAX_TEXT = 200;

/** A box name without its case and spaces, which differ between versions of the sheet ("DEXmod ", "CHamod"). */
const key = (name: string) => name.toLowerCase().replace(/\s+/g, "");

const text = (value: string | undefined): string | null => {
    const trimmed = value?.replace(/\r\n?/g, "\n").trim();
    return trimmed && trimmed !== "--" ? trimmed : null;
};

const short = (value: string | null): string | null =>
    value === null ? null : value.length > MAX_TEXT ? value.slice(0, MAX_TEXT - 1).trimEnd() + "…" : value;

/** "+8" → 8, "18" → 18, "0.5 lb." → 0.5; null when there's no number. */
const number = (value: string | undefined): number | null => {
    const match = value?.match(/[-+−]?\d+(?:\.\d+)?/);
    return match ? Number(match[0].replace("−", "-")) : null;
};

const modifier = (score: number) => Math.floor((score - 10) / 2);
const proficiency = (level: number) => 2 + Math.floor((Math.min(level, 20) - 1) / 4);
const signed = (n: number) => (n >= 0 ? `+${n}` : `${n}`);
const plural = (n: number, word: string) => `${n} ${word}${n === 1 ? "" : "s"}`;

/** Leaves out the values that weren't found, so they don't overwrite anything. */
function filled(values: Record<string, SheetValue | undefined>): SheetValues {
    return Object.fromEntries(Object.entries(values).filter(([, value]) => value !== null && value !== undefined)) as SheetValues;
}

/** "Fighter 5 / Wizard 2" → classes "Fighter / Wizard", level 7. */
export function classAndLevel(value: string | null): { className: string | null; level: number | null } {
    if (!value) {
        return { className: null, level: null };
    }
    const parts = value.split("/").map(part => part.trim().match(/^(.*?)\s*(\d+)$/));
    if (parts.some(part => !part)) {
        return { className: value, level: null };
    }
    return {
        className: parts.map(part => part![1]).join(" / "),
        level: parts.reduce((sum, part) => sum + Number(part![2]), 0)
    };
}

/** "1d10 + 8d8" → 9 dice, of the most common size: the sheet holds a single die. */
export function hitDiceTotal(value: string | null): { count: number; die: string } | null {
    const counts = new Map<string, number>();
    for (const [, count, size] of (value ?? "").matchAll(/(\d+)\s*(d\d+)/gi)) {
        const die = size.toLowerCase();
        counts.set(die, (counts.get(die) ?? 0) + Number(count));
    }
    if (counts.size === 0) {
        return null;
    }
    // The sort is stable: of dice equally common, the first listed.
    const [[die]] = [...counts].sort(([, a], [, b]) => b - a);
    return { count: [...counts.values()].reduce((sum, count) => sum + count, 0), die };
}

interface Casting {
    ability: Ability;
    dc: number | null;
    attack: number | null;
}

/**
 * The spellcasting to put on the sheet, which holds one ability. A multiclass character's boxes list a value per
 * class ("INT / WIS", "13 / 15", "+5 / +7"): the one with the highest save DC is taken, then the highest attack,
 * then the class with the most levels. The DC and attack are always that same class's.
 */
export function mainCasting(boxes: Record<"classes" | "abilities" | "dcs" | "attacks", string | null>, classLevel: string | null): Casting | null {
    const parts = (value: string | null) => (value ?? "").split("/").map(part => part.trim());
    const classes = parts(boxes.classes);
    const abilities = parts(boxes.abilities);
    const dcs = parts(boxes.dcs);
    const attacks = parts(boxes.attacks);
    // A value given once counts for every class.
    const at = (values: string[], i: number): string | undefined => (values.length === 1 ? values[0] : values[i]);
    const levels = new Map(parts(classLevel).map(part => {
        const { className, level } = classAndLevel(part);
        return [className?.toLowerCase(), level ?? 0];
    }));

    const found: (Casting & { level: number })[] = [];
    for (let i = 0; i < Math.max(abilities.length, dcs.length, attacks.length); i++) {
        const ability = ABILITIES.find(ability => ability === at(abilities, i)?.toLowerCase());
        if (ability) {
            found.push({
                ability,
                dc: number(at(dcs, i)),
                attack: number(at(attacks, i)),
                level: levels.get(at(classes, i)?.toLowerCase()) ?? 0
            });
        }
    }
    found.sort((a, b) => (b.dc ?? 0) - (a.dc ?? 0) || (b.attack ?? 0) - (a.attack ?? 0) || b.level - a.level);
    return found[0] ?? null;
}

/** "=== WEAPONS ===\nSimple Weapons\n\n=== LANGUAGES ===\nCommon" → its parts by heading. */
function headedParts(value: string | null): Map<string, string> {
    const parts = new Map<string, string>();
    let heading = "";
    for (const line of (value ?? "").split("\n").map(line => line.trimEnd())) {
        const head = line.match(/^=+\s*(.*?)\s*=+$/);
        if (head) {
            heading = head[1];
        } else if (line.trim()) {
            parts.set(heading, [parts.get(heading), line.trim()].filter(Boolean).join("\n"));
        }
    }
    return parts;
}

const titleCase = (value: string) => value.toLowerCase().replace(/\b\w/g, letter => letter.toUpperCase());

/**
 * One text that was cut into several boxes. The cut may fall inside a line, where a space joins it, or between two
 * lines, whose break is lost with it.
 */
function joinBoxes(parts: string[]): string {
    return parts.map(part => part.replace(/\r\n?/g, "\n")).reduce((all, part) => {
        if (!all || !part || /\n\s*$/.test(all) || /^[^\S\n]*\n/.test(part)) {
            return all + part;
        }
        // A heading, an entry or a "|" line always starts a line of its own.
        const startsLine = /^\s*(?:=+[^\S\n]*[^=\s]|\*\s|\|)/.test(part);
        // An entry's line ends with its page: "* Lucky • PHB-2024 200". Digits after it are the rest of the number.
        const entryDone = /(?:^|\n)\*\s[^\n]*•[^\n]*\d\s*$/.test(all) && !/^\s*\d/.test(part);
        if (startsLine || entryDone) {
            return `${all}\n${part}`;
        }
        return /\s$/.test(all) || /^\s/.test(part) ? all + part : `${all} ${part}`;
    }, "");
}

/**
 * The features and traits: their text is spread over several boxes and divided by headings ("=== WIZARD FEATURES
 * ===") into entries ("* Arcane Recovery • PHB-2024 166"), each with its description and, on lines of its own
 * starting "|", its uses ("| 1 / Long Rest • Special") or choices ("| Diviner").
 */
export function features(value: string): SheetRow[] {
    const rows: SheetRow[] = [];
    let source = "";
    let row: { name: string; source: string; uses: number | null; recovers: string | null; notes: string[] } | null = null;
    const finish = () => {
        if (row) {
            rows.push(filledRow({
                name: short(row.name),
                source: short(row.source || null),
                max: row.uses,
                left: row.uses,
                recovers: row.recovers,
                notes: row.notes.join("\n").replace(/\n{3,}/g, "\n\n").trim() || null
            }));
        }
        row = null;
    };
    for (const line of value.split("\n").map(line => line.trimEnd())) {
        const heading = line.match(/^=+\s*(.*?)\s*=+$/);
        const entry = line.match(/^\*\s+(.*?)\s*(?:•.*)?$/);
        if (heading) {
            finish();
            source = titleCase(heading[1].replace(/\b(FEATURES|TRAITS|SPECIES)\b/gi, "").trim());
            if (source === "Feats") {
                source = "Feat";
            }
        } else if (entry) {
            finish();
            row = { name: entry[1].replace(/^\d+:\s*/, ""), source, uses: null, recovers: null, notes: [] };
        } else if (row) {
            const uses = line.match(/^\s*\|\s*(\d+)\s*\/\s*(Short|Long) Rest/i);
            if (uses && row.uses === null) {
                row.uses = Number(uses[1]);
                row.recovers = `${uses[2][0].toUpperCase()}${uses[2].slice(1).toLowerCase()} rest`;
            } else if (!/^\s*\|\s*Special\s*$/i.test(line)) {
                row.notes.push(line.replace(/^\s*\|\s*/, "").replace(/\s*•\s*$/, "").trimEnd());
            }
        }
    }
    finish();
    return rows;
}

function filledRow(cells: Record<string, string | number | boolean | null>): SheetRow {
    return Object.fromEntries(Object.entries(cells).filter(([, cell]) => cell !== null && cell !== false && cell !== ""));
}

/**
 * A character sheet in the official layout, as D&D Beyond fills it, on the 5th Edition sheet. Null when the PDF
 * isn't one: it has no ability scores.
 */
export function fromDndBeyondPdf(fields: PdfField[]): SheetImport | null {
    const boxes = new Map<string, string>();
    for (const field of fields) {
        const name = key(field.name);
        if (!boxes.has(name) || (!boxes.get(name) && field.value)) {
            boxes.set(name, field.value);
        }
    }
    const get = (name: string) => text(boxes.get(name));
    const scores = Object.fromEntries(ABILITIES.map(ability => [ability, number(boxes.get(ability))])) as Record<Ability, number | null>;
    if (ABILITIES.filter(ability => scores[ability] !== null).length < 3) {
        return null;
    }
    const groups: ImportGroup[] = [];
    const add = (id: string, label: string, summary: string, values: Record<string, SheetValue | undefined>) => {
        const kept = filled(values);
        if (Object.keys(kept).length > 0) {
            groups.push({ id, label, summary, values: kept });
        }
    };
    const mod = (ability: Ability) => modifier(scores[ability] ?? 10);

    const featureRows = features(joinBoxes([...Array(12).keys()].map(i => boxes.get(`featurestraits${i + 1}`) ?? "")));
    // D&D Beyond lists the subclass as the choice made for the class's "Subclass" feature.
    const subclassRow = featureRows.find(row => /\bSubclass$/i.test(String(row.name)) && row.notes && !String(row.notes).includes("\n"));
    const subclass = subclassRow ? short(String(subclassRow.notes)) : null;

    // Who they are.
    const { className, level } = classAndLevel(get("classlevel"));
    const xp = number(get("experiencepoints") ?? undefined);
    add("basics", "Class, level and background",
        [get("race"), className && level ? `${subclass ? `${subclass} ` : ""}${className} ${level}` : className, get("background"), get("alignment")]
            .filter(Boolean).join(" · "),
        {
            race: short(get("race")),
            class: short(className),
            subclass,
            level,
            background: short(get("background")),
            alignment: short(get("alignment")),
            xp
        });
    const prof = proficiency(level ?? 1);

    // Ability scores, saves and skills.
    add("abilities", "Ability scores",
        ABILITIES.filter(ability => scores[ability] !== null).map(ability => `${titleCase(ability)} ${scores[ability]}`).join(" · "),
        scores);

    const saves: Record<string, string> = {};
    const saveBonuses: number[] = [];
    for (const ability of ABILITIES) {
        const [, proficient, save] = SAVES[ability];
        const trained = Boolean(get(proficient));
        saves[`${ability}_save`] = trained ? "proficient" : "none";
        const shown = number(boxes.get(save));
        if (shown !== null) {
            saveBonuses.push(shown - mod(ability) - (trained ? prof : 0));
        }
    }
    // Something that adds to every save (a cloak of protection) shows in each of them alike.
    const saveBonus = saveBonuses.length === 6 && saveBonuses.every(bonus => bonus === saveBonuses[0]) && saveBonuses[0] !== 0
        ? saveBonuses[0] : null;
    const skills = Object.fromEntries(Object.entries(SKILLS).map(([skill, box]) =>
        [skill, RANKS[get(box)?.toUpperCase() ?? ""] ?? (get(box) ? "proficient" : "none")]));
    const trainedSaves = ABILITIES.filter(ability => saves[`${ability}_save`] === "proficient");
    const trainedSkills = Object.entries(skills).filter(([, rank]) => rank !== "none");
    add("proficiencies", "Saves and skills",
        [trainedSaves.length ? `Saves: ${trainedSaves.map(titleCase).join(", ")}` : null,
         trainedSkills.length ? `${plural(trainedSkills.length, "skill")} trained` : null].filter(Boolean).join(" · "),
        { ...saves, save_bonus: saveBonus, ...skills });

    // Fighting.
    const ac = number(boxes.get("ac"));
    const initiative = number(boxes.get("init"));
    const maxHp = number(boxes.get("maxhp"));
    const speedText = get("speed");
    const speeds = speedText?.split(/,\s*|\n/).map(part => part.trim()).filter(Boolean) ?? [];
    const hitDice = hitDiceTotal(get("total"));
    const inspired = get("inspiration");
    add("combat", "Armor class, hit points and speed",
        [ac !== null ? `AC ${ac}` : null, maxHp !== null ? `HP ${maxHp}` : null, initiative !== null ? `Initiative ${signed(initiative)}` : null,
         speeds[0] ?? null, hitDice ? `Hit dice ${hitDice.count}${hitDice.die}` : null].filter(Boolean).join(" · "),
        {
            // The armor it shows is whatever makes the total: the sheet adds Dexterity to it, uncapped.
            armor: ac !== null ? ac - mod("dex") : null,
            initiative_bonus: initiative !== null && initiative !== mod("dex") ? initiative - mod("dex") : null,
            speed: number(speeds[0]),
            other_speeds: short(speeds.slice(1).join(", ") || null),
            hp: maxHp !== null ? { current: maxHp, max: maxHp } : null,
            hit_dice: hitDice ? { current: hitDice.count } : null,
            hit_die: hitDice ? hitDice.die : null,
            temp_hp: number(get("temphp") ?? undefined),
            inspiration: inspired && inspired !== "Off" ? true : null
        });

    // What they know.
    const known = headedParts(get("proficiencieslang"));
    const languages = known.get("LANGUAGES") ?? null;
    const training = [...known].filter(([heading]) => heading !== "LANGUAGES")
        .map(([heading, items]) => (heading ? `${titleCase(heading)}: ${items.split("\n").join(", ")}` : items)).join("\n");
    const resistances = get("defenses")?.replace(/^Resistances\s*-\s*/i, "") ?? null;
    add("senses", "Senses, resistances, languages and training",
        [get("additionalsenses"), resistances && `Resists ${resistances}`, languages?.replace(/\n/g, ", ")].filter(Boolean).join(" · "),
        {
            senses: short(get("additionalsenses")),
            resistances: short(resistances?.replace(/\n/g, "; ") ?? null),
            languages: short(languages?.replace(/\n/g, ", ") ?? null),
            proficiencies: training || null
        });

    // Attacks: "Wpn Name", "Wpn Name 2"…, with "Wpn1 AtkBonus", "Wpn1 Damage", "Wpn Notes 1".
    const attacks: SheetRow[] = [];
    const seen = new Set<string>();
    for (let i = 1; i <= 20; i++) {
        const name = get(i === 1 ? "wpnname" : `wpnname${i}`);
        if (!name) {
            continue;
        }
        const damage = get(`wpn${i}damage`)?.match(/^(\S+)\s*(.*)$/);
        const row = filledRow({
            name: short(name),
            to_hit: get(`wpn${i}atkbonus`)?.match(/^[-+]?\d+$/) ? number(get(`wpn${i}atkbonus`)!) : null,
            damage: damage ? damage[1] : null,
            type: damage ? short(damage[2] || null) : null,
            notes: short([get(`wpn${i}atkbonus`)?.match(/^[-+]?\d+$/) ? null : get(`wpn${i}atkbonus`), get(`wpnnotes${i}`)]
                .filter(Boolean).join(" · ") || null)
        });
        const same = JSON.stringify(row);
        if (!seen.has(same)) {
            seen.add(same);
            attacks.push(row);
        }
    }
    add("attacks", "Attacks", `${plural(attacks.length, "attack")}: ${attacks.map(row => row.name).join(", ")}`,
        { attacks: attacks.length ? attacks : null });

    // Spells, in rows numbered down the spell pages under a heading per level ("=== 1st LEVEL ===", "4 Slots OOOO", or
    // "2 Pact OO" for a warlock's).
    const slots: Record<string, ResourceValue> = {};
    let pact: { count: number; level: number } | null = null;
    const spells: SheetRow[] = [];
    let spellLevel = 0;
    const rows = new Map<string, Record<string, string>>();
    for (const field of fields) {
        const name = field.name.trim();
        const heading = name.match(/^spellHeader\d+$/) ? field.value.match(/(CANTRIP)|(\d+)\w*\s+LEVEL/i) : null;
        if (heading) {
            spellLevel = heading[1] ? 0 : Number(heading[2]);
            continue;
        }
        if (/^spellSlotHeader\d+$/.test(name)) {
            const count = field.value.match(/(\d+)\s*Slots?/i);
            if (count && spellLevel > 0) {
                slots[`slots_${spellLevel}`] = { current: Number(count[1]), max: Number(count[1]) };
            }
            const pactCount = field.value.match(/(\d+)\s*Pact/i);
            if (pactCount && spellLevel > 0) {
                pact = { count: Number(pactCount[1]), level: spellLevel };
            }
            continue;
        }
        const cell = name.match(/^spell(Prepared|Name|Source|SaveHit|CastingTime|Range|Components|Duration|Page|Notes)(\d+)$/);
        if (cell && field.value.trim()) {
            const row = rows.get(cell[2]) ?? { level: String(spellLevel) };
            row[cell[1]] = field.value.trim();
            rows.set(cell[2], row);
        }
    }
    const spellNames = new Set<string>();
    for (const row of rows.values()) {
        if (!row.Name) {
            continue;
        }
        const ritual = /\[R\]/.test(row.Name);
        const name = row.Name.replace(/\s*\[R\]\s*/g, " ").trim();
        if (spellNames.has(`${row.level}:${name}`)) {
            continue;
        }
        spellNames.add(`${row.level}:${name}`);
        const concentration = /^Concentration/i.test(row.Duration ?? "");
        const duration = (row.Duration ?? "").replace(/^Concentration,\s*/i, "");
        const limited = row.Notes?.match(/^(\d+\/(?:LR|SR))\b/);
        spells.push(filledRow({
            level: Number(row.level),
            name: short(name),
            prepared: Boolean(row.Prepared),
            time: short(row.CastingTime ? CASTING_TIMES[row.CastingTime] ?? row.CastingTime : null),
            range: short(row.Range ?? null),
            components: short(row.Components?.replace(/,\s*/g, ", ") ?? null),
            duration: short(duration ? duration[0].toUpperCase() + duration.slice(1) : null),
            concentration,
            ritual,
            notes: [row.SaveHit && row.SaveHit !== "--" ? row.SaveHit : null, row.Source,
                limited ? `${limited[1].replace("LR", "long rest").replace("SR", "short rest")}` : null, row.Page]
                .filter(Boolean).join(" · ") || null
        }));
    }
    const casting = mainCasting({
        classes: get("spellcastingclass0"),
        abilities: get("spellcastingability0"),
        dcs: get("spellsavedc0"),
        attacks: get("spellatkbonus0")
    }, get("classlevel"));
    const castingAbility = casting?.ability ?? null;
    const dc = casting?.dc ?? null;
    const attack = casting?.attack ?? null;
    const castingMod = castingAbility ? mod(castingAbility) : null;
    add("spellcasting", "Spellcasting and spell slots",
        [castingAbility ? `${titleCase(castingAbility)}` : null, dc !== null ? `DC ${dc}` : null, attack !== null ? `Attack ${signed(attack)}` : null,
         Object.keys(slots).length ? `Slots ${Object.values(slots).map(slot => slot.max).join("/")}` : null,
         pact ? `Pact slots ${pact.count} (level ${pact.level})` : null].filter(Boolean).join(" · "),
        {
            spell_ability: castingAbility,
            spell_dc_bonus: dc !== null && castingMod !== null && dc !== 8 + prof + castingMod ? dc - 8 - prof - castingMod : null,
            spell_attack_bonus: attack !== null && castingMod !== null && attack !== prof + castingMod ? attack - prof - castingMod : null,
            ...slots,
            pact_slots: pact ? { current: pact.count, max: pact.count } : null,
            pact_level: pact ? pact.level : null
        });
    add("spells", "Spells",
        `${plural(spells.length, "spell")}${spells.some(row => row.level === 0) ? `, ${spells.filter(row => row.level === 0).length} of them cantrips` : ""}`,
        { spells: spells.length ? spells : null });

    add("features", "Features and traits", `${plural(featureRows.length, "feature")}`, { features: featureRows.length ? featureRows : null });

    // Equipment: "Eq Name0", "Eq Qty0", "Eq Weight0"…, and the attuned items, then coins.
    const items: SheetRow[] = [];
    for (let i = 0; i < 200; i++) {
        const name = get(`eqname${i}`);
        if (name) {
            items.push(filledRow({ name: short(name), number: number(get(`eqqty${i}`) ?? undefined), weight: number(get(`eqweight${i}`) ?? undefined) }));
        }
    }
    for (let i = 1; i <= 10; i++) {
        const name = get(`attunedname${i}`);
        if (name) {
            items.push(filledRow({
                name: short(name),
                number: number(get(`attunedqty${i}`) ?? undefined),
                weight: number(get(`attunedweight${i}`) ?? undefined),
                attuned: true
            }));
        }
    }
    const coins = Object.fromEntries(["cp", "sp", "ep", "gp", "pp"].map(coin => [coin, number(get(coin) ?? undefined)]));
    add("items", "Items and coins",
        [items.length ? plural(items.length, "item") : null,
         ...Object.entries(coins).filter(([, amount]) => amount).map(([coin, amount]) => `${amount} ${coin}`)].filter(Boolean).join(" · "),
        { inventory: items.length ? items : null, ...coins });

    // Who they are, in words.
    const looks = [get("gender"), get("age") && `age ${get("age")}`, get("size"), get("height"), get("weight"),
        get("skin") && `${get("skin")} skin`, get("eyes") && `${get("eyes")} eyes`, get("hair") && `${get("hair")} hair`, get("faith")]
        .filter(Boolean).join(", ");
    const description = [looks, get("appearance"), get("backstory") && `Backstory\n${get("backstory")}`].filter(Boolean).join("\n\n");
    const personality = [["Personality", get("personalitytraits")], ["Ideals", get("ideals")], ["Bonds", get("bonds")], ["Flaws", get("flaws")]]
        .filter(([, value]) => value).map(([label, value]) => `${label}: ${value}`).join("\n\n");
    const notes = [get("alliesorganizations") && `Allies and organizations\n${get("alliesorganizations")}`,
        get("additionalnotes1"), get("additionalnotes2")].filter(Boolean).join("\n\n");
    add("story", "Description, personality and backstory",
        [looks, get("backstory") ? "backstory" : null, personality ? "personality" : null].filter(Boolean).join(" · "),
        { description: description || null, personality: personality || null, notes: notes || null });

    return { name: get("charactername"), size: get("size"), groups };
}

/**
 * The values to save from the groups taken, and what the sheet held in those fields before. Lists and plain
 * values are replaced; for hit points, spell slots and hit dice the player's current count stays, so importing
 * mid-adventure doesn't heal anyone.
 */
export function importedValues(current: SheetValues, groups: ImportGroup[]): { values: SheetValues; shown: SheetValues } {
    const values: SheetValues = {};
    const shown: SheetValues = {};
    for (const group of groups) {
        for (const [field, value] of Object.entries(group.values)) {
            const before = current[field] ?? null;
            let next = value;
            if (isResource(value) && isResource(before) && before.current !== null && before.current !== undefined) {
                const max = value.max ?? null;
                next = { ...value, current: max === null ? before.current : Math.min(before.current, max) };
            }
            values[field] = next;
            shown[field] = before;
        }
    }
    return { values, shown };
}

const isResource = (value: SheetValue | undefined): value is ResourceValue =>
    typeof value === "object" && value !== null && !Array.isArray(value);

/** The parts of an import that this sheet has fields for. */
export function fitImport(found: SheetImport, definition: SheetDefinition): ImportGroup[] {
    const keys = new Set(definition.sections.flatMap(section => section.fields.map(field => field.key)));
    return found.groups
        .map(group => ({ ...group, values: Object.fromEntries(Object.entries(group.values).filter(([key]) => keys.has(key))) }))
        .filter(group => Object.keys(group.values).length > 0);
}
