# Savage Worlds

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19. The rules aren't free to read, so most of this comes from **secondary sources that don't always name the edition**. Check against the Adventure Edition's book before building. † = not confirmed in any source read.

## What the sheet holds

- **Five attributes** (Agility, Smarts, Spirit, Strength, Vigor) and the **skills** as *dice*: d4, d6, d8, d10, d12, and d12 + 1 and up†.
- **Derived:** Parry = 2 + half of Fighting, Toughness = 2 + half of Vigor, + armor; Pace 6 with a running die of d6.
- **Edges and hindrances**, powers with power points, gear and weight†.
- **Bennies** (3 each session), **wounds** (3) and **fatigue** (2 levels†). Advances and ranks instead of levels†.

## Dice and outcomes

- **The trait's die and a d6, the wild die; the higher counts.** Player characters and important enemies have the wild die, others don't.
- Every die that shows its highest number **aces**: roll it again and add.
- The target is usually 4; every 4 above it is a **raise**. A 1 on both dice is a critical failure.
- Without the skill: d4 − 2.
- **Damage** adds several dice, each of which can ace, and has no wild die. It is compared with Toughness, with raises as wounds.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Wounds (each −1 to rolls), fatigue (−1 each†), Shaken, Bennies, power points, ammunition |
| Taking a wound | A Benny for a Vigor roll that removes one per success and raise |
| Time | Power points come back by the hour; the number differs between sources, so it is uncertain |
| Start of a session | Bennies back to 3 |

## Conditions

Shaken, and others such as Distracted, Vulnerable or Stunned†. They end through a roll or at a certain moment, not by counting rounds.

## Roles

| Role | Filled by |
|---|---|
| `hp` | **Nothing that fits.** Wounds count *up*, and 3 isn't out yet: the next one is |
| `defense` | Parry. Toughness matters as much, and there is one place |
| `speed` | Pace |
| `initiative` | **Cards, not dice:** one from a deck of 54 each, highest first, jokers on top, dealt again every round† |
| `summary` | `Parry {parry} · Toughness {toughness}`, with the concept as text |
| `conditions` | The list, without `rounds` |

## Mapping to today's engine

**Fits**
- Wounds and fatigue as tracks, with a `CALCULATED` penalty used in every roll; Bennies and power points as `RESOURCE`s.
- Success and raise as `outcomes` (4, 8, 12 and up).
- Parry and Toughness, if a trait is also known as a number: a `SKILL` with ranks "d4" to "d12" whose bonuses are 4 to 12.

**With a workaround**
- The trait's die: a `TEXT` field "d8" with `die`. The engine accepts `@die + @penalty`, but formulas can't read the text, so the size has to be entered twice. And it is a single die that doesn't ace.

**Missing**
- **Sides from a field**, so that a trait at d8 rolls a d8.
- **Exploding dice** (`1d8!`).
- **The better of two different dice** (`1d8!` or `1d6!`): keep-highest works only among equal dice.
- The role `hp` for wounds.
- Initiative with cards. `1d54` gives duplicates, isn't dealt again and knows no jokers.

Four of the five are needed for a first roll. That makes it the largest step but one.

## Rights

*Not legal advice.*

- **Not open.** Pinnacle has a free **Fan License**: nothing may cost money, the "Savage Worlds Fan" logo has to be shown unaltered, with a notice that the game references the system; no text from the rulebooks and no settings. Its page **doesn't mention software, apps or virtual tabletops: uncertain**. Selling anything needs another licence.
- **For MythKeeper:** ask Pinnacle before using the name. Without an answer, a neutral "Trait dice (d4 to d12)" with generic field names.

## Sources

- [Savage Worlds on Wikipedia](https://en.wikipedia.org/wiki/Savage_Worlds) (its rules section is marked as lacking sources), [rulespal's rules text](https://rulespal.com/savage-worlds/rulebook) (no edition named, and it seems to be older than the Adventure Edition)
- Rights: [Pinnacle's licensing page](https://shop.peginc.com/pages/licensing)
