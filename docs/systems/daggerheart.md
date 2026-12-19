# Daggerheart

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19 against **SRD 2.0** (25 August 2026). † = not confirmed in a source read for this review.

## What the sheet holds

- **Profile:** class and subclass, ancestry, community, level 1 to 10 in four tiers (1, 2–4, 5–7, 8–10).
- **Six traits** as modifiers: Agility, Strength, Finesse, Instinct, Presence, Knowledge.
- **Evasion** (about 10, from the class), **hit points** (5 or 6 at the start in the classes looked at, at most 12), **stress** (6, at most 12), **hope** (2 to start with, at most 6).
- **Armor:** a score, as many slots, and two **damage thresholds** (the armor's + level).
- **Proficiency:** how many damage dice a weapon rolls.
- **Experiences:** short texts with a modifier (+2 at the start). **Domain cards:** at most five active, the rest in a vault.
- **Gold** in handfuls and larger units†.

## Dice and outcomes

- **Two d12, one for hope and one for fear**, + trait, against a difficulty. *Which* die is higher matters: with hope the player gains 1 hope, with fear the GM gains 1 fear. Equal dice are a critical success: 1 hope, and 1 stress less.
- **Advantage adds a d6, disadvantage takes one off.**
- **Damage** is compared with the thresholds and marks 1, 2 or 3 hit points; an armor slot lowers that by one step. A critical hit adds the dice's highest possible total.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Hit points, stress, armor slots, hope, uses of cards |
| Short rest | Two moves: 1d4 + tier of hit points, stress or armor slots, or 1 hope |
| Long rest | Two moves: all hit points, all stress, all armor, hope, or a project |

The GM's fear (at most 12) belongs to the table, not to a sheet.

## Conditions

Hidden, Restrained and Vulnerable, without values. The last stress makes a character Vulnerable.

## Roles

| Role | Filled by |
|---|---|
| `hp` | Hit points, kept as slots *left*. "Down" at 0 is right: marking the last one is the death move |
| `defense` | Evasion |
| `speed` | Nothing: distances are ranges |
| `initiative` | Nothing: the spotlight moves with the story |
| `summary` | `Level {level} · {ancestry} {class}` |
| `conditions` | The list, without `rounds` |

## Mapping to today's engine

**Fits, more than expected**
- **The duality roll.** Written as `1d12 + 1d12 + @agility`, `@natural` is the first die, hope, and the other is `@total - @agility - @natural`. Three `outcomes` then tell critical, hope and fear and change hope and stress. Tested.
- Tiers, thresholds and maxima as formulas; hope, stress and armor slots as `RESOURCE`s.
- Short rests: "1d4 + tier" as rolls offered with the rest (`anytime`). Long rests recover everything, with unwanted lines unticked.

**With a workaround**
- Hit points count down instead of being marked.
- The player compares damage with the thresholds and takes 1, 2 or 3.
- Proficiency: the player types "2d8+3" and changes it when leveling.
- "Choose two" on a rest isn't checked.

**Missing**
- Advantage as an extra d6. `"advantage": 12` would double the hope die, which is wrong. A d6 in the same roll also breaks the sum above, so outcomes need to know each die by name.
- Damage dice whose number is a formula.
- Critical damage that adds the highest total.
- Damage turned into a number of hit points by thresholds.
- Two colours of dice in the chat, and a counter of the GM's fear for the table.

## Rights

*Not legal advice.*

- The SRD is **Public Game Content** under the **Darrington Press Community Gaming License 2.0** (August 2026). It allows sharing in listed formats only. Virtual tabletops are allowed **if they are on Darrington Press' list**; sharing on any other "is prohibited unless separately approved in writing", and even on those only without earning money. The list names Roll20, Demiplane, Foundry, Alchemy and Fantasy Grounds, according to an FAQ of July 2025.
- MythKeeper isn't on the list. Private play among friends isn't "sharing" under the licence, so a group that builds its own template (5.8) for its own table seems fine. Shipping a preset with MythKeeper is another matter: **uncertain at best**.
- **For MythKeeper:** **no Daggerheart preset or name before written approval from Darrington Press.** With approval: their logo, copyright notice, attribution, links, and a note of changes.

## Sources

- [Official SRD page and changes in 2.0](https://www.daggerheart.com/srd), [SRD 2.0 (PDF)](https://www.daggerheart.com/wp-content/uploads/2026/08/DH_SRD_2_2026_08_25.pdf), [unofficial web version](https://daggerheartsrd.com/rules/)
- Rights: [licence page with FAQ and list](https://darringtonpress.com/license), [licence 2.0 (PDF)](https://darringtonpress.com/wp-content/uploads/2026/08/DPCGL_2.0_AUG_26_2026.pdf), sections 1.5 to 1.9 and 4
