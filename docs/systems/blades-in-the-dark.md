# Blades in the Dark style (action ratings)

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19 against the SRD. † = not confirmed in a source read for this review.

## What the sheet holds

- **Profile:** playbook, heritage, background, vice†, look†. **No level**.
- **Twelve actions**, 0 to 4 dots, in three attributes. An attribute's rating is the number of its actions with at least one dot.
- **Stress** (9 boxes†, more through a crew upgrade) and **trauma** (chosen from eight; the fourth ends the career).
- **Harm:** short texts in rows, from lesser to severe (2, 2 and 1 places†), and a healing clock.
- **Armor:** three boxes to tick (armor, heavy, special).
- **Load:** light, normal or heavy, with a check per item carried.
- **Coin** (4) and **stash** (40), special abilities, contacts, experience tracks per attribute and playbook.
- **A crew sheet shared by everyone:** tier, hold, rep (12), heat (9), wanted level (4), turf, upgrades, gangs†.

## Dice and outcomes

- **A pool of d6 as large as the rating; only the highest counts.** 1 to 3 goes badly, 4 or 5 is a success at a cost, 6 a full success, two or more sixes a critical.
- **With no dice:** roll two and keep the lowest; no critical.
- Extra dice: 2 stress for pushing yourself, 1 for help from a teammate.
- **Position and effect** are agreed before the roll. There is no target number.
- **Resistance:** the attribute's pool; it costs 6 minus the highest die in stress, and a critical clears 1.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Stress, harm, armor, items, coin; heat and rep of the crew; clocks of 4, 6 or 8 parts |
| Downtime | Two activities each: clearing stress with a pool of the lowest attribute, healing (1, 2, 3 or 5 parts of the clock), training, lowering heat, long projects |
| Next score | Armor and load start again |

## Conditions

No list of states. Harm and trauma are short texts with a consequence and stay until healed, or for good.

## Roles

| Role | Filled by |
|---|---|
| `hp` | **Nothing that fits.** Stress counts *up* to trouble |
| `defense`, `speed`, `initiative` | Nothing. There is no turn order, and a campaign can already switch initiative off |
| `summary` | `{playbook} · Stress {stress} · {trauma}` |
| `conditions` | Harm as a list works: name, and level as a second column |

## Mapping to today's engine

**Fits**
- Attribute ratings: `min(1, @hunt) + min(1, @study) + …`.
- Stress, coin and stash as `RESOURCE`s, the rest as `TRACK`s (at most 30 boxes), trauma as public `TEXT`.
- What resisting costs, as an outcome: `stress: change 6 - @total` on a roll that keeps the highest. Tested with a fixed number of dice.
- Downtime as a rest for armor and load.

**With a workaround**
- Clocks as tracks: boxes instead of a circle.
- The crew as an unclaimed character with its own template: everybody can read it, and only the GM can change it.
- Harm as text fields or a list, without fixed places per row.

**Missing**
- **The pool itself.** The number of dice in a roll is fixed in the template, so `@hunt` can't decide it, and nothing handles zero dice. This is the heart of the game.
- **Two sixes.** `@natural` gives only the highest die.
- Adding dice at the moment of rolling.
- The role `hp` for something that counts up: stress 0 would show a token as "down".
- A sheet that belongs to the campaign.

## Rights

*Not legal advice.*

- The **SRD** is under **Creative Commons Attribution 3.0**. Its licensing page gives a required paragraph that starts "This work is based on Blades in the Dark": copy it from there, with the link to the licence. The page doesn't mention software.
- Not included: the city, its people, art and maps. "Blades in the Dark" may not be in a product's title, and its logo needs permission. The "Forged in the Dark" logo may be used with its own text.
- **For MythKeeper:** the preset can use the SRD's own terms, with the attribution shown next to the template and on the legal page (X.18). Named neutrally, "Heist crew (Forged in the Dark)", after checking the wording for that mark.

## Sources

- [Core system](https://bladesinthedark.com/core-system), [action roll](https://bladesinthedark.com/action-roll), [actions and attributes](https://bladesinthedark.com/actions-attributes), [stress and trauma](https://bladesinthedark.com/stress-trauma), [harm](https://bladesinthedark.com/consequences-harm), [resistance and armor](https://bladesinthedark.com/resistance-armor), [downtime](https://bladesinthedark.com/downtime-activities), [clocks](https://bladesinthedark.com/progress-clocks), [crew](https://bladesinthedark.com/crew)
- [Copy of the SRD text](https://github.com/amazingrando/blades-in-the-dark-srd-content) (load, coin, stash, rep, heat, wanted level); [the three armor boxes](https://roll20.net/compendium/BITD/Rules:Character%20playbook), from a search excerpt
- Rights: [licensing page](https://bladesinthedark.com/licensing)
