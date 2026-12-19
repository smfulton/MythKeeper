# Call of Cthulhu style (percentile)

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19 against the 7th edition. † = not confirmed in a source read for this review; ‡ = only in a secondary source.

## What the sheet holds

- **Profile:** occupation, age, residence†. No class and **no level**.
- **Eight characteristics** as percentages (STR, CON, SIZ, DEX, APP, INT, POW, EDU†), with their half and fifth.
- **Some fifty skills**† as percentages with half and fifth, a tick for "used with success", and free ones (languages, crafts).
- **Derived:** hit points (CON + SIZ) / 10, magic points POW / 5, sanity that starts at POW and can't pass 99 minus the Mythos skill‡, luck 3d6 × 5, build and damage bonus from STR + SIZ, movement.
- **Weapons**, belongings, background and story.

## Dice and outcomes

- **d100, at or under the skill.** At or under half is a hard success, a fifth an extreme one. 01 is a critical†; 100 is a fumble, or 96 to 100 with a skill below 50‡.
- **Bonus and penalty dice:** one more *tens* die, keeping the lower or the higher. That isn't the same as rolling d100 twice.
- **Pushing:** a second try with higher stakes. **Luck** can be spent 1 for 1 to lower a roll, as an optional rule‡.
- **Opposed rolls** compare the levels of success.
- Damage is ordinary dice, with the damage bonus as dice (+1d4).

## Counted in play and on rests

| When | What |
|---|---|
| In play | Hit points, magic points, sanity, luck, ticks on skills, ammunition† |
| Every hour | 1 magic point‡ |
| Every day | 1 hit point without a major wound |
| Every week with a major wound | A CON roll for 1d3 hit points, or 2d3 |
| End of a session | For every ticked skill: d100 *above* the skill adds 1d10 to it |

## Conditions

Major wound (half the maximum or more in one blow), unconscious, dying, temporary insanity (5 or more sanity in one roll, then an INT roll) and indefinite insanity (a fifth in one day‡). They have no values or rounds.

## Roles

| Role | Filled by |
|---|---|
| `hp` | Hit points. "Bloodied" at half isn't a major wound, which is about one blow |
| `defense` | Nothing. Armor at most, usually 0; the Dodge skill is rolled |
| `speed` | Movement rate |
| `initiative` | `@dex`: no die, highest first. Works today: 55 gives 55 |
| `summary` | `{occupation} · Sanity {sanity}` |
| `conditions` | The list, without `rounds` |

Sanity deserves a place in the party view, and there is none beyond the summary, which other players can read.

## Mapping to today's engine

**Fits**
- The whole roll of a skill: `1d100` with `outcomes` such as `@total <= floor(@library / 5)`. Tested for all six results, the changing fumble range included. So **roll-under needs no new dice on the sheet**, only in `/roll`.
- Derived values as formulas, sanity as a `RESOURCE` with `maxFormula: 99 - @mythos`, ticks as a `TRACK` of one box or a `CHECKBOX` with `play`.
- An hour and a day as "rests".

**With a workaround**
- The same six outcomes are repeated on every skill, some fifty times.
- Half and fifth take two `CALCULATED` fields per skill. The outcome already names the level, so a preset can do without.
- Damage bonus typed into the weapon's damage.
- Improvement: a roll says "improves"; the 1d10 is rolled and typed by hand.
- Race, class and level appear on the character form and mean nothing here.

**Missing**
- Bonus and penalty dice. `"advantage": 100` gives `2d100kl1`, which has other chances and always keeps the lower as "disadvantage", the wrong way round for rolling under.
- Outcomes in a list, for free skills and for the skill in a weapon's row.
- One set of outcomes shared by many fields.
- An effect that rolls dice ("add 1d10"), and one that ticks a `CHECKBOX`.

## Rights

*Not legal advice.*

- **Call of Cthulhu** is a trademark of Chaosium. Its Fan Material Policy (revised 13 October 2023) **excludes software, apps and virtual tabletops** and points them to a commercial licence. Web-based character sheets that calculate are allowed when they cost nothing and carry the notice, but MythKeeper as a whole is a virtual tabletop.
- Chaosium's **Basic Roleplaying: Universal Game Engine** is under the **ORC licence**, with a notice. Trademarks, Call of Cthulhu among them, are excluded. It is the open relative, not the same game: its levels of success may differ, and what exactly is licensed should be read in the book†.
- **For MythKeeper:** a neutral name, "Percentile investigation", with generic field names. No "Call of Cthulhu", logo or Mythos text. Ask Chaosium first if the name is ever wanted.

## Sources

- Chaosium's rules wiki: [game system](https://cthulhuwiki.chaosium.com/rules/game-system.html), [combat](https://cthulhuwiki.chaosium.com/rules/combat.html), [wounds and healing](https://cthulhuwiki.chaosium.com/rules/hit-points-wounds-and-healing.html), [sanity](https://cthulhuwiki.chaosium.com/rules/sanity.html), [rewards](https://cthulhuwiki.chaosium.com/rules/rewards-of-success.html)
- Secondary: [Roll20 compendium, secondary attributes](https://roll20.net/compendium/coc/Rules:Part%20Two%20Secondary%20Attributes), [Alchemy help](https://help.alchemyrpg.com/en/articles/10157823-call-of-cthulhu)
- Rights: [Fan Material Policy](https://chaosium.com/fan-material-policy), [Basic Roleplaying under the ORC](https://www.chaosium.com/orclicense/)
