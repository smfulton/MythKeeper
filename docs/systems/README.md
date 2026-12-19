# Review of other systems (5.6)

What eight popular games need from MythKeeper's sheets and dice, and in which order to build presets for them (5.7).
Checked 2026-12-19 against the engine as it is after 5.5 and against the sources named in each document. Nothing was built.

| System | Document | How much works today | Biggest gap | Rights |
|---|---|---|---|---|
| Powered by the Apocalypse | [powered-by-the-apocalypse.md](powered-by-the-apocalypse.md) | Nearly all | Outcomes in lists | 🟢 Dungeon World: CC BY 3.0 |
| Pathfinder 2e | [pathfinder-2e.md](pathfinder-2e.md) | Most | Conditions with values, doubled damage | 🟡 Rules under the ORC; the name isn't |
| Call of Cthulhu | [call-of-cthulhu.md](call-of-cthulhu.md) | Most, skill rolls included | Bonus and penalty dice | 🟡 Neutral name only: its fan policy excludes virtual tabletops |
| Fate | [fate.md](fate.md) | Most | Real Fate dice, stress as health | 🟢 CC BY 3.0 |
| Daggerheart | [daggerheart.md](daggerheart.md) | Nearly all, duality dice included | Advantage as an extra d6 | 🔴 Only virtual tabletops on the publisher's list |
| Blades in the Dark | [blades-in-the-dark.md](blades-in-the-dark.md) | Little: no action rolls | Dice pools | 🟢 SRD: CC BY 3.0 |
| Savage Worlds | [savage-worlds.md](savage-worlds.md) | Little: no trait rolls | Dice sizes from a field, exploding, cards | 🟡 Free fan licence; says nothing about software |
| Vampire / World of Darkness | [vampire.md](vampire.md) | Little: no rolls | Nearly everything about its rolls | 🟡 Free and non-commercial only |

**In short**

- **Result bands and roll-under already work on a sheet.** The `outcomes` of 5.4 do both. They are missing only in what is typed after `/roll`. Rows that read "dice for PbtA" or "for percentile" can shrink.
- **The real hole is the dice pool**: no roll can take its *number* or *size* of dice from a field. That blocks Blades, Savage Worlds and Vampire.
- **Health that fills up** has no place in the role `hp`. Five of the eight have it: Blades, Fate, Savage Worlds, Vampire, and the harm of most games like Apocalypse World.
- **Rights decide more than the engine.** Daggerheart would be one of the easiest presets and has to wait for written approval.

*How this was checked:* the claims "fits" and "missing" about rolls and roles were run through the real engine with small templates, which weren't kept.
Facts about the games come from official pages where possible; each document marks what couldn't be confirmed. Nothing here is legal advice.

## Where MythKeeper still assumes 5th Edition

| Where | What it assumes | Who it doesn't fit |
|---|---|---|
| **Token health** (`MapTokenService.health`) | More is better; "bloodied" at half or less, "down" at 0 | Wounds, harm and stress that count up. Pathfinder and Call of Cthulhu have no "half" either, though it does no harm there |
| **Role `hp`** (`CompiledTemplate.checkRoles`) | One field, and a `RESOURCE` | Tracks; two tracks (Fate, Vampire); wounds with fatigue |
| **`rolls.advantage`** (`DiceRoller.withEdge`) | One die is rolled twice, the better one counts, and higher is better | +1 die (Blades), +1d6 (Daggerheart), 3d6 keeping two (some Apocalypse games), another tens die and lower is better (Call of Cthulhu) |
| **Its buttons** | Always "Advantage" and "Disadvantage" | Fortune and misfortune, bonus and penalty dice |
| **`rolls.critical`** (`SheetRollService`) | A critical is a natural number of `from` *or more*; the only effect is twice the dice | Pathfinder (10 above, everything doubled), Daggerheart (equal dice, highest total added), Call of Cthulhu (low is good), pools (two sixes, two tens) |
| **`@natural`** | The highest kept die of the first dice | Pools, where it matters how many, and a second kind of dice |
| **A typed or written roll** | The number and size of the dice are fixed | Pools, trait dice, proficiency dice |
| **Initiative** (`CombatService`, `TurnOrder`) | Everyone has a number, rolled once; without the role it is 1d20; highest first; ties go to player characters | Cards dealt every round (Savage Worlds), choosing who is next (Fate), ties to the enemies (Pathfinder). Games without any order switch it off in the campaign's settings, which exists |
| **Conditions** | A name, and at most rounds that count down at the end of the turn and end at 0 | Values that stay (clumsy 1) and values that change numbers |
| **Profile** (character form, `level` 1 to 30) | Race, class and level for every character | No level: Blades, Fate, Call of Cthulhu, Vampire, Savage Worlds. No race: Blades, Call of Cthulhu, Vampire |
| **Enemies on the map** | "HP" typed on the token | Games that count wounds or harm |
| **The party view** | One defense number | Parry and Toughness; two thresholds |

What turned out to be free of it: formulas, ranks, outcomes, rests (a scene, an hour or a downtime is one too), lists, and `defense` and `speed` being optional.

## Gaps, put together

Sizes are rough: **S** up to a small change on both sides, **M** about half a feature such as 5.3, **L** a feature of its own.
**5.7** means needed for a preset recommended below; **later** means it can wait.

### Rolls on the sheet

| # | Proposal | Who needs it | Size | When |
|---|---|---|---|---|
| R1 | **Shared outcomes:** a template names sets (`"outcomeSets"`), and a roll says which one it uses. Their formulas know the roll's own number as `@value`, so one set of six serves all percentile skills | All but Pathfinder; Call of Cthulhu most | S–M | **5.7**, first |
| R2 | **Outcomes and `when` in a list's column**, with `@row.column` in their formulas. Effects stay limited to fields | PbtA (own moves), Call of Cthulhu (free skills, weapons), Daggerheart | M | **5.7**, first |
| R3 | **Edge modes** instead of one number: `TWICE` (today), `EXTRA_DIE` (+1d6 / −1d6), `KEEP` (3d6 keeping two), `TENS` (percentile), `POOL` (one die more or fewer); with own button names | Call of Cthulhu, Daggerheart, PbtA, Blades, Pathfinder (names) | M | **5.7**, each mode with its preset |
| R4 | **More criticals:** `DOUBLE_TOTAL` and `ADD_MAXIMUM`, and a `critical` mark on an outcome instead of only "natural 20 or more" | Pathfinder, Daggerheart | S | **5.7** (`DOUBLE_TOTAL`) |
| R5 | **Dice from a field:** number and size by formula, as in `(@hunt)d6kh1` or `1d(@fighting)`, with `whenZero` for an empty pool (`2d6kl1`) | Blades, Savage Worlds, Vampire, Daggerheart (proficiency) | M | **5.7**, before Blades |
| R6 | **More to ask of a result:** how many dice show a number or more (`@count6`), and each group of dice by name (`@hope`, `@fear`) | Blades, Vampire, Daggerheart | M | **5.7**, with R5 |
| R7 | **A question when rolling:** a number such as the DC (`@target`), or a choice of field | Pathfinder (degrees), Vampire (attribute + skill), PbtA | M | Later; the GM compares, as in 5e |
| R8 | **After the roll:** roll some dice again or add 2, paid from a field | Fate, Vampire, Pathfinder (hero points) | M–L | Later |
| R9 | **Effects that roll dice** (`1d10`), and effects on a `CHECKBOX` | Call of Cthulhu (improvement), Daggerheart | S–M | Later |

### Dice (4.1 version 3)

| # | Proposal | Who needs it | Size | When |
|---|---|---|---|---|
| D1 | **Fate dice** `4dF`, drawn with + and − | Fate | S | **5.7**, with Fate (`4d3 - 8` does until then) |
| D2 | **Bonus and penalty dice** for d100: more tens dice, one units die | Call of Cthulhu | S–M | **5.7**, with percentile |
| D3 | **Success counting** `5d10>=6`; the target belongs to the template, since it is 6, 8 or variable | Vampire and relatives | M | Later, with Vampire |
| D4 | **Exploding dice** `1d8!`, with a limit | Savage Worlds | S–M | Later, with Savage Worlds |
| D5 | **The best of different dice** (`{1d8!, 1d6!}kh1`) | Savage Worlds | M | Later, with D4 |
| D6 | **Dice of two kinds in one pool**, told apart by colour | Vampire; colour only: Daggerheart | M | Later |
| D7 | Roll-under and result bands typed after `/roll` | Nobody's sheet | S | Later: the sheet does it already |

### Fields and formulas

| # | Proposal | Who needs it | Size | When |
|---|---|---|---|---|
| F1 | **Boxes by formula** (`boxesFormula`) for a `TRACK` | Fate, Vampire, Daggerheart, Blades (crew upgrades) | S | **5.7**, with Fate |
| F2 | **Adding up a list's column**, e.g. `sum(gear.weight)` | Pathfinder (Bulk), PbtA (load), Savage Worlds, and 5e, which left it open in 5.2 | S–M | Later, worth it for all |
| F3 | **Calculated columns** in a list | Pathfinder (second and third attack), Call of Cthulhu | M | Later |
| F4 | **A track with two kinds of marks** | Vampire | M | Later |
| F5 | **Damage by thresholds**: an amount becomes 1, 2 or 3 | Daggerheart, Savage Worlds | M | Later |
| F6 | **The look of a track:** boxes, dots or a clock | Blades, Vampire | S | Later, with 5.8 |
| F7 | **A sheet of the group**, not of one character | Blades (crew) | L | Later; an unclaimed "crew" character does until then |

A new field type isn't needed for any recommended preset: `TRACK`, `SKILL` and `LIST` grow a little. Neither are functions such as *and* and *or*: multiplying and nested `if`s do it.

### Roles and the rest of the app

| # | Proposal | Who needs it | Size | When |
|---|---|---|---|---|
| A1 | **Health that counts up.** `hp` may also name a `TRACK`, or be `{ "field": "wounds", "counts": "UP", "hurtFrom": 2, "downAt": 4 }`; tokens, party view and the rule for who sees what read it | Blades, Fate, Savage Worlds, Vampire, other PbtA games | M | **5.7**, with Fate or Blades, whichever is first |
| A2 | **A value for a condition** beside `rounds`, shown on the token ("Clumsy 1") | Pathfinder | S | **5.7**, with Pathfinder |
| A3 | **Conditions that change numbers** | Pathfinder, Savage Worlds, PbtA | L | Later; perhaps never, it is easy to get wrong |
| A4 | **Initiative rules in the template:** who wins a tie, and the dice of those without a sheet | Pathfinder | S | **5.7**, with Pathfinder |
| A5 | **Initiative by cards**, dealt each round | Savage Worlds | M–L | Later |
| A6 | **An order without numbers:** the one who acted picks the next | Fate, Daggerheart | M | Later; initiative is switched off |
| A7 | **Profile without race, class or level**: the character form asks only what the template has | Call of Cthulhu, Blades, Fate, Savage Worlds, Vampire | S–M | **5.7**, with the first of these |
| A8 | **More numbers in the party view** (`extra`, up to three) | Call of Cthulhu (sanity), Savage Worlds (Toughness), Blades | S | Later |
| A9 | **A counter for the table**, such as the GM's fear | Daggerheart | S–M | Later |
| A10 | **The preset's licence** next to it: attribution, link, "changes were made", and on the legal page (X.18) | Fate, Blades, Dungeon World; all others with a notice | S | **5.7**, before the first preset based on an open text |

## Recommended order for 5.7

Every preset is its own branch, with what it needs built first. What comes early opens the most for the least, has clear rights, or both.

| # | Preset (working name) | Build first | Why here |
|---|---|---|---|
| 1 | **Fantasy moves (2d6)**, based on Dungeon World | R1, R2, A10 | Works almost entirely today, so it tests the preset path at little risk. Its rights are clear. R1 and R2 serve four or more others |
| 2 | **Ranked d20 fantasy**, Pathfinder 2e style | R4 (`DOUBLE_TOTAL`), A2, A4, R3 (names) | The closest to 5e, so likely the most useful, and all its gaps are small. It is the largest template to write. Read Paizo's licence pages first |
| 3 | **Percentile investigation**, Call of Cthulhu style | D2 with R3 (`TENS`), A7 | Built on R1 and R2. Neutral name |
| 4 | **Fate Condensed style** | D1, F1, A1 | The clearest rights, a small template. Brings health that counts up |
| 5 | **Heist crew**, Blades in the Dark style | R5, R6 with R3 (`POOL`) | The first dice pool, which Savage Worlds and Vampire need too. The crew sheet (F7) can follow |
| 6 | **Daggerheart** | Written approval; then R3 (`EXTRA_DIE`), R4 (`ADD_MAXIMUM`), R6 | Little work, so ask now. With approval it can move up to third place |
| 7 | **Trait dice**, Savage Worlds style | D4, D5, A5; an answer from Pinnacle about software | Much work for one game, with uncertain rights |
| 8 | **Modern horror (d10 pools)**, World of Darkness style | D3, D6, R7, R8, F4 | The most work of all, and tied to MythKeeper staying free if it uses the name |

**Where to stop before 5.8:** after number 5. By then the engine knows bands, degrees, roll-under, Fate dice, pools and health in both directions, and the custom sheet builder can offer all of it.
Numbers 6 to 8 can come after the builder, when someone asks for them.

**For the user, outside the code:** ask Darrington Press (Daggerheart) and Pinnacle (Savage Worlds) about a free virtual tabletop, and decide about paid features, since Savage Worlds' fan licence and the Dark Pack hold only while everything is free.

## Rights in one table

*Not legal advice. All checked 2026-12-19; the links are in each document. Get proper advice before MythKeeper is offered to the public.*

| System | Licence | May be named? | May be included |
|---|---|---|---|
| Dungeon World | CC BY 3.0 | As what the preset is based on, in the credit; a trademark policy wasn't found | Its text with credit; we use names and formulas |
| "Powered by the Apocalypse" | A policy that couldn't be read at its source | **Uncertain** | Nothing beyond the mechanics |
| Pathfinder 2e | ORC for rules; trademarks and setting reserved. Read from search excerpts only | **Uncertain**, so no | Field names and formulas; the ORC notice if licensed text is copied |
| Call of Cthulhu | Fan policy that excludes software and virtual tabletops. Basic Roleplaying is under the ORC | No, without a commercial licence | Generic field names and formulas |
| Fate | CC BY 3.0 | In the attribution and with the "Powered by Fate" logo, on its terms | SRD text with attribution |
| Blades in the Dark | SRD: CC BY 3.0 | Not in a title; "Forged in the Dark" with its text | SRD text with attribution; no setting |
| Savage Worlds | Free fan licence, logo and notice required; software isn't mentioned | **Uncertain**, so ask | No text from the books |
| Daggerheart | Community Gaming License 2.0: virtual tabletops only from the publisher's list | No, without written approval | Nothing, without written approval |
| Vampire / World of Darkness | Dark Pack: free and non-commercial, logo and notice required | Perhaps, while everything is free; **uncertain** for a virtual tabletop | No rules text, clans or setting |

The rule from 5.2 still holds: presets hold field names and formulas, never rules text, and have neutral names. An open licence adds an attribution (A10), not a reason to copy more.
