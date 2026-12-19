-- Version 2 of the 5th Edition fantasy preset: what can be rolled, and its rules for advantage and
-- critical hits. The fields are those of version 1 (V23), so every character's values still fit.
UPDATE sheet_template SET version = 2, updated_at = CURRENT_TIMESTAMP, definition = $json$
{
    "sections": [
        {"key": "profile", "label": "Profile", "fields": [
            {"key": "race", "type": "TEXT", "label": "Race / Ancestry", "profile": "RACE"},
            {"key": "class", "type": "TEXT", "label": "Class", "profile": "CLASS"},
            {"key": "subclass", "type": "TEXT", "label": "Subclass", "public": true},
            {"key": "level", "type": "NUMBER", "label": "Level", "profile": "LEVEL", "min": 1, "max": 30},
            {"key": "background", "type": "TEXT", "label": "Background"},
            {"key": "alignment", "type": "TEXT", "label": "Alignment"},
            {"key": "xp", "type": "NUMBER", "label": "Experience points", "min": 0},
            {"key": "prof", "type": "CALCULATED", "label": "Proficiency bonus", "formula": "2 + floor((min(@level, 20) - 1) / 4)", "signed": true},
            {"key": "inspiration", "type": "CHECKBOX", "label": "Inspiration"}
        ]},
        {"key": "abilities", "label": "Abilities", "fields": [
            {"key": "str", "type": "ABILITY", "label": "Strength", "min": 1, "max": 30, "default": 10, "modifier": "floor((@str - 10) / 2)", "roll": {"dice": "1d20 + @str_mod", "label": "Strength check"}},
            {"key": "dex", "type": "ABILITY", "label": "Dexterity", "min": 1, "max": 30, "default": 10, "modifier": "floor((@dex - 10) / 2)", "roll": {"dice": "1d20 + @dex_mod", "label": "Dexterity check"}},
            {"key": "con", "type": "ABILITY", "label": "Constitution", "min": 1, "max": 30, "default": 10, "modifier": "floor((@con - 10) / 2)", "roll": {"dice": "1d20 + @con_mod", "label": "Constitution check"}},
            {"key": "int", "type": "ABILITY", "label": "Intelligence", "min": 1, "max": 30, "default": 10, "modifier": "floor((@int - 10) / 2)", "roll": {"dice": "1d20 + @int_mod", "label": "Intelligence check"}},
            {"key": "wis", "type": "ABILITY", "label": "Wisdom", "min": 1, "max": 30, "default": 10, "modifier": "floor((@wis - 10) / 2)", "roll": {"dice": "1d20 + @wis_mod", "label": "Wisdom check"}},
            {"key": "cha", "type": "ABILITY", "label": "Charisma", "min": 1, "max": 30, "default": 10, "modifier": "floor((@cha - 10) / 2)", "roll": {"dice": "1d20 + @cha_mod", "label": "Charisma check"}}
        ]},
        {"key": "saves", "label": "Saving throws", "fields": [
            {"key": "str_save", "type": "SKILL", "label": "Strength", "base": "@str_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @str_save", "label": "Strength save"}},
            {"key": "dex_save", "type": "SKILL", "label": "Dexterity", "base": "@dex_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @dex_save", "label": "Dexterity save"}},
            {"key": "con_save", "type": "SKILL", "label": "Constitution", "base": "@con_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @con_save", "label": "Constitution save"}},
            {"key": "int_save", "type": "SKILL", "label": "Intelligence", "base": "@int_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @int_save", "label": "Intelligence save"}},
            {"key": "wis_save", "type": "SKILL", "label": "Wisdom", "base": "@wis_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @wis_save", "label": "Wisdom save"}},
            {"key": "cha_save", "type": "SKILL", "label": "Charisma", "base": "@cha_mod + @save_bonus", "ranks": "save", "roll": {"dice": "1d20 + @cha_save", "label": "Charisma save"}},
            {"key": "save_bonus", "type": "NUMBER", "label": "Bonus to all saves", "signed": true}
        ]},
        {"key": "skills", "label": "Skills", "fields": [
            {"key": "acrobatics", "type": "SKILL", "label": "Acrobatics (Dex)", "base": "@dex_mod", "ranks": "skill", "roll": {"dice": "1d20 + @acrobatics", "label": "Acrobatics"}},
            {"key": "animal_handling", "type": "SKILL", "label": "Animal Handling (Wis)", "base": "@wis_mod", "ranks": "skill", "roll": {"dice": "1d20 + @animal_handling", "label": "Animal Handling"}},
            {"key": "arcana", "type": "SKILL", "label": "Arcana (Int)", "base": "@int_mod", "ranks": "skill", "roll": {"dice": "1d20 + @arcana", "label": "Arcana"}},
            {"key": "athletics", "type": "SKILL", "label": "Athletics (Str)", "base": "@str_mod", "ranks": "skill", "roll": {"dice": "1d20 + @athletics", "label": "Athletics"}},
            {"key": "deception", "type": "SKILL", "label": "Deception (Cha)", "base": "@cha_mod", "ranks": "skill", "roll": {"dice": "1d20 + @deception", "label": "Deception"}},
            {"key": "history", "type": "SKILL", "label": "History (Int)", "base": "@int_mod", "ranks": "skill", "roll": {"dice": "1d20 + @history", "label": "History"}},
            {"key": "insight", "type": "SKILL", "label": "Insight (Wis)", "base": "@wis_mod", "ranks": "skill", "roll": {"dice": "1d20 + @insight", "label": "Insight"}},
            {"key": "intimidation", "type": "SKILL", "label": "Intimidation (Cha)", "base": "@cha_mod", "ranks": "skill", "roll": {"dice": "1d20 + @intimidation", "label": "Intimidation"}},
            {"key": "investigation", "type": "SKILL", "label": "Investigation (Int)", "base": "@int_mod", "ranks": "skill", "roll": {"dice": "1d20 + @investigation", "label": "Investigation"}},
            {"key": "medicine", "type": "SKILL", "label": "Medicine (Wis)", "base": "@wis_mod", "ranks": "skill", "roll": {"dice": "1d20 + @medicine", "label": "Medicine"}},
            {"key": "nature", "type": "SKILL", "label": "Nature (Int)", "base": "@int_mod", "ranks": "skill", "roll": {"dice": "1d20 + @nature", "label": "Nature"}},
            {"key": "perception", "type": "SKILL", "label": "Perception (Wis)", "base": "@wis_mod", "ranks": "skill", "roll": {"dice": "1d20 + @perception", "label": "Perception"}},
            {"key": "performance", "type": "SKILL", "label": "Performance (Cha)", "base": "@cha_mod", "ranks": "skill", "roll": {"dice": "1d20 + @performance", "label": "Performance"}},
            {"key": "persuasion", "type": "SKILL", "label": "Persuasion (Cha)", "base": "@cha_mod", "ranks": "skill", "roll": {"dice": "1d20 + @persuasion", "label": "Persuasion"}},
            {"key": "religion", "type": "SKILL", "label": "Religion (Int)", "base": "@int_mod", "ranks": "skill", "roll": {"dice": "1d20 + @religion", "label": "Religion"}},
            {"key": "sleight_of_hand", "type": "SKILL", "label": "Sleight of Hand (Dex)", "base": "@dex_mod", "ranks": "skill", "roll": {"dice": "1d20 + @sleight_of_hand", "label": "Sleight of Hand"}},
            {"key": "stealth", "type": "SKILL", "label": "Stealth (Dex)", "base": "@dex_mod", "ranks": "skill", "roll": {"dice": "1d20 + @stealth", "label": "Stealth"}},
            {"key": "survival", "type": "SKILL", "label": "Survival (Wis)", "base": "@wis_mod", "ranks": "skill", "roll": {"dice": "1d20 + @survival", "label": "Survival"}},
            {"key": "passive_perception", "type": "CALCULATED", "label": "Passive Perception", "formula": "10 + @perception + @passive_bonus"},
            {"key": "passive_investigation", "type": "CALCULATED", "label": "Passive Investigation", "formula": "10 + @investigation + @passive_bonus"},
            {"key": "passive_insight", "type": "CALCULATED", "label": "Passive Insight", "formula": "10 + @insight + @passive_bonus"},
            {"key": "passive_bonus", "type": "NUMBER", "label": "Passive bonus", "signed": true}
        ]},
        {"key": "combat", "label": "Combat", "fields": [
            {"key": "ac", "type": "CALCULATED", "label": "Armor class", "formula": "@armor + if(@armor_dex <= 0, 0, min(@dex_mod, @armor_dex)) + @shield + @ac_bonus"},
            {"key": "initiative", "type": "CALCULATED", "label": "Initiative", "formula": "@dex_mod + @initiative_bonus", "signed": true, "roll": {"dice": "1d20 + @initiative", "label": "Initiative"}},
            {"key": "speed", "type": "NUMBER", "label": "Speed (ft.)", "min": 0, "default": 30},
            {"key": "other_speeds", "type": "TEXT", "label": "Other speeds"},
            {"key": "hp", "type": "RESOURCE", "label": "Hit points", "min": 0},
            {"key": "temp_hp", "type": "NUMBER", "label": "Temporary hit points", "min": 0},
            {"key": "hit_dice", "type": "RESOURCE", "label": "Hit dice left", "min": 0, "maxFormula": "@level"},
            {"key": "hit_die", "type": "TEXT", "label": "Hit die", "suggestions": ["d6", "d8", "d10", "d12"]},
            {"key": "death_successes", "type": "TRACK", "label": "Death save successes", "boxes": 3, "roll": {"dice": "1d20", "label": "Death save"}},
            {"key": "death_failures", "type": "TRACK", "label": "Death save failures", "boxes": 3},
            {"key": "exhaustion", "type": "TRACK", "label": "Exhaustion", "boxes": 6},
            {"key": "concentration", "type": "TEXT", "label": "Concentrating on"},
            {"key": "armor", "type": "NUMBER", "label": "Armor (10 without)", "min": 0, "default": 10},
            {"key": "armor_dex", "type": "NUMBER", "label": "Most Dex added to armor", "min": 0, "default": 10},
            {"key": "shield", "type": "NUMBER", "label": "Shield", "signed": true},
            {"key": "ac_bonus", "type": "NUMBER", "label": "Other AC bonus", "signed": true},
            {"key": "initiative_bonus", "type": "NUMBER", "label": "Initiative bonus", "signed": true},
            {"key": "conditions", "type": "LIST", "label": "Conditions", "public": true, "columns": [
                {"key": "name", "type": "TEXT", "label": "Condition", "suggestions": ["Blinded", "Charmed", "Deafened", "Frightened", "Grappled", "Incapacitated", "Invisible", "Paralyzed", "Petrified", "Poisoned", "Prone", "Restrained", "Stunned", "Unconscious"]},
                {"key": "rounds", "type": "NUMBER", "label": "Rounds left", "min": 0},
                {"key": "notes", "type": "TEXT", "label": "Notes"}
            ]}
        ]},
        {"key": "attacks", "label": "Attacks", "fields": [
            {"key": "attacks", "type": "LIST", "label": "Attacks", "columns": [
                {"key": "name", "type": "TEXT", "label": "Name"},
                {"key": "to_hit", "type": "NUMBER", "label": "To hit", "signed": true, "roll": {"dice": "1d20 + @row.to_hit", "label": "{name} · Attack", "damage": "damage"}},
                {"key": "damage", "type": "TEXT", "label": "Damage", "roll": {"dice": "@row.damage", "label": "{name} · Damage · {type}"}},
                {"key": "type", "type": "TEXT", "label": "Type", "suggestions": ["Acid", "Bludgeoning", "Cold", "Fire", "Force", "Lightning", "Necrotic", "Piercing", "Poison", "Psychic", "Radiant", "Slashing", "Thunder"]},
                {"key": "range", "type": "TEXT", "label": "Range"},
                {"key": "notes", "type": "TEXT", "label": "Notes"}
            ]}
        ]},
        {"key": "spellcasting", "label": "Spellcasting", "fields": [
            {"key": "spell_ability", "type": "SKILL", "label": "Spellcasting ability", "base": "0", "ranks": "casting"},
            {"key": "spell_dc", "type": "CALCULATED", "label": "Spell save DC", "formula": "8 + @prof + @spell_ability + @spell_dc_bonus"},
            {"key": "spell_attack", "type": "CALCULATED", "label": "Spell attack", "formula": "@prof + @spell_ability + @spell_attack_bonus", "signed": true, "roll": {"dice": "1d20 + @spell_attack", "label": "Spell attack"}},
            {"key": "spell_dc_bonus", "type": "NUMBER", "label": "Save DC bonus", "signed": true},
            {"key": "spell_attack_bonus", "type": "NUMBER", "label": "Spell attack bonus", "signed": true}
        ]},
        {"key": "spells", "label": "Spell slots and spells", "fields": [
            {"key": "slots_1", "type": "RESOURCE", "label": "Level 1 slots left", "min": 0},
            {"key": "slots_2", "type": "RESOURCE", "label": "Level 2 slots left", "min": 0},
            {"key": "slots_3", "type": "RESOURCE", "label": "Level 3 slots left", "min": 0},
            {"key": "slots_4", "type": "RESOURCE", "label": "Level 4 slots left", "min": 0},
            {"key": "slots_5", "type": "RESOURCE", "label": "Level 5 slots left", "min": 0},
            {"key": "slots_6", "type": "RESOURCE", "label": "Level 6 slots left", "min": 0},
            {"key": "slots_7", "type": "RESOURCE", "label": "Level 7 slots left", "min": 0},
            {"key": "slots_8", "type": "RESOURCE", "label": "Level 8 slots left", "min": 0},
            {"key": "slots_9", "type": "RESOURCE", "label": "Level 9 slots left", "min": 0},
            {"key": "pact_slots", "type": "RESOURCE", "label": "Pact slots left", "min": 0},
            {"key": "pact_level", "type": "NUMBER", "label": "Pact slot level", "min": 1, "max": 9},
            {"key": "spells", "type": "LIST", "label": "Spells", "columns": [
                {"key": "level", "type": "NUMBER", "label": "Level", "min": 0, "max": 9},
                {"key": "name", "type": "TEXT", "label": "Name"},
                {"key": "prepared", "type": "CHECKBOX", "label": "Prepared"},
                {"key": "time", "type": "TEXT", "label": "Casting time", "suggestions": ["Action", "Bonus action", "Reaction", "1 minute", "10 minutes", "1 hour"]},
                {"key": "range", "type": "TEXT", "label": "Range"},
                {"key": "components", "type": "TEXT", "label": "Components"},
                {"key": "duration", "type": "TEXT", "label": "Duration"},
                {"key": "concentration", "type": "CHECKBOX", "label": "Conc."},
                {"key": "ritual", "type": "CHECKBOX", "label": "Ritual"},
                {"key": "notes", "type": "LONG_TEXT", "label": "Notes"}
            ]}
        ]},
        {"key": "features", "label": "Features and proficiencies", "fields": [
            {"key": "features", "type": "LIST", "label": "Features", "columns": [
                {"key": "name", "type": "TEXT", "label": "Name"},
                {"key": "source", "type": "TEXT", "label": "Source"},
                {"key": "left", "type": "NUMBER", "label": "Uses left", "min": 0},
                {"key": "max", "type": "NUMBER", "label": "Uses", "min": 0},
                {"key": "recovers", "type": "TEXT", "label": "Recovers", "suggestions": ["Short rest", "Long rest", "Dawn"]},
                {"key": "notes", "type": "LONG_TEXT", "label": "Notes"}
            ]},
            {"key": "proficiencies", "type": "LONG_TEXT", "label": "Armor, weapon and tool proficiencies"},
            {"key": "languages", "type": "TEXT", "label": "Languages"},
            {"key": "senses", "type": "TEXT", "label": "Senses"},
            {"key": "resistances", "type": "TEXT", "label": "Resistances"}
        ]},
        {"key": "inventory", "label": "Inventory", "fields": [
            {"key": "inventory", "type": "LIST", "label": "Items", "columns": [
                {"key": "name", "type": "TEXT", "label": "Item"},
                {"key": "number", "type": "NUMBER", "label": "Number", "min": 0},
                {"key": "weight", "type": "NUMBER", "label": "Weight (lb.)", "min": 0, "decimals": true},
                {"key": "equipped", "type": "CHECKBOX", "label": "Equipped"},
                {"key": "attuned", "type": "CHECKBOX", "label": "Attuned"},
                {"key": "notes", "type": "TEXT", "label": "Notes"}
            ]},
            {"key": "cp", "type": "NUMBER", "label": "Copper", "min": 0},
            {"key": "sp", "type": "NUMBER", "label": "Silver", "min": 0},
            {"key": "ep", "type": "NUMBER", "label": "Electrum", "min": 0},
            {"key": "gp", "type": "NUMBER", "label": "Gold", "min": 0},
            {"key": "pp", "type": "NUMBER", "label": "Platinum", "min": 0},
            {"key": "coins", "type": "CALCULATED", "label": "All coins, in gold", "formula": "@cp / 100 + @sp / 10 + @ep / 2 + @gp + @pp * 10"},
            {"key": "capacity", "type": "CALCULATED", "label": "Can carry (lb.)", "formula": "@str * 15"}
        ]},
        {"key": "story", "label": "Story", "fields": [
            {"key": "description", "type": "LONG_TEXT", "label": "Description", "profile": "DESCRIPTION"},
            {"key": "personality", "type": "LONG_TEXT", "label": "Personality, ideals, bonds and flaws"},
            {"key": "notes", "type": "LONG_TEXT", "label": "Notes"}
        ]}
    ],
    "ranks": {
        "save": [
            {"key": "none", "label": "Untrained"},
            {"key": "proficient", "label": "Proficient", "bonus": "@prof"}
        ],
        "skill": [
            {"key": "none", "label": "Untrained"},
            {"key": "half", "label": "Half", "bonus": "floor(@prof / 2)"},
            {"key": "proficient", "label": "Proficient", "bonus": "@prof"},
            {"key": "expertise", "label": "Expertise", "bonus": "2 * @prof"}
        ],
        "casting": [
            {"key": "none", "label": "None", "bonus": "0 / 0"},
            {"key": "int", "label": "Intelligence", "bonus": "@int_mod"},
            {"key": "wis", "label": "Wisdom", "bonus": "@wis_mod"},
            {"key": "cha", "label": "Charisma", "bonus": "@cha_mod"}
        ]
    },
    "roles": {
        "hp": "hp",
        "defense": "ac",
        "speed": "speed",
        "initiative": "1d20 + @initiative",
        "summary": "Level {level} · {race} {class}"
    },
    "rolls": {
        "advantage": 20,
        "critical": {"from": 20, "damage": "DOUBLE_DICE"}
    }
}
$json$
WHERE template_key = 'fifth-edition';
