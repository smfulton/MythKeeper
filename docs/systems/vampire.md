# Vampire / World of Darkness style

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19, mainly Vampire: The Masquerade, 5th edition. The rules aren't free to read in full, so several points rest on **help pages of other tabletops**. † = not confirmed in a source read; ‡ = only in one secondary source.

## What the sheet holds

- **Profile:** clan, generation, sire, predator type†. **No level**.
- **Nine attributes and 27 skills**†, 0 to 5 dots, with specialties.
- **Disciplines** with powers, by dots. Blood potency, advantages and flaws†.
- **Health** (Stamina + 3)‡ and **willpower** (Composure + Resolve)‡, each a row of boxes with **two kinds of marks**: superficial and aggravated.
- **Hunger**, 0 to 5. **Humanity**, 0 to 10, with **stains** in the same row.
- Convictions, touchstones and ambitions as text†.

## Dice and outcomes

- **A pool of d10: an attribute + a skill, chosen for every roll.** Each 6 or more is a success; the number needed is the difficulty. A pair of tens counts as four successes: a critical.
- **Hunger dice** take the place of as many normal dice as the character's hunger. A critical with a ten on one is *messy*; a failure with a 1 on one is *bestial*.
- **Willpower:** roll up to three normal dice again.
- **Rouse check:** one die; below 6, hunger goes up by 1.
- **Damage** is how far the attack beat the defense + the weapon.

Relatives differ: Chronicles of Darkness counts 8 or more, and older editions have a target that changes, usually 6. So the number has to be part of the template.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Hunger, both tracks, stains |
| A full track | Two dice fewer on the rolls it concerns |
| Every night | A Rouse check on waking; one aggravated health for another‡ |
| Start of a session | Willpower, by Composure or Resolve, whichever is higher‡ |
| End of a session | The stains: a roll that can cost humanity‡ |

## Conditions

Impaired, frenzy and compulsions. Few, without counters.

## Roles

| Role | Filled by |
|---|---|
| `hp` | **Nothing that fits:** health fills up, with two kinds of damage |
| `defense`, `speed` | Nothing: defending is a roll |
| `initiative` | Nothing by default: the kind of action decides‡ |
| `summary` | `{clan} · Hunger {hunger}`, if the players agree to show it |
| `conditions` | The list, without `rounds` |

## Mapping to today's engine

**Fits**
- Dots as `NUMBER`s or `TRACK`s, pools as `CALCULATED` numbers to read, hunger as a `TRACK` with the Rouse check as its roll (`1d10`, with the outcome `@total < 6`: hunger + 1).

**With a workaround**
- Health as a `RESOURCE` of boxes left, with aggravated damage as a separate number. Superficial damage that turns into aggravated is done by hand.
- Rolling by hand: the tray rolls `7d10` and the player counts.

**Missing: nearly everything about a roll**
- A pool from the sheet, and counting successes at a number.
- Choosing attribute and skill when rolling; 9 × 27 combinations can't all be fields.
- Pairs of tens, and a second kind of dice within one pool.
- Rolling some dice again afterwards.
- A track with two kinds of marks, and one with a formula for its boxes.
- `hp` from such a track.

## Rights

*Not legal advice.*

- **Not open.** Paradox's **Dark Pack** agreement allows fan work that earns nothing, and names character sheets, online character generators (apps too, if free and without purchases) and virtual dice rollers. It asks for the Dark Pack logo, a copyright notice and a line saying it isn't official. Donations are allowed. Paradox can change or end it.
- No rules text. Clans, the setting and the marks belong to Paradox.
- It fits only **while all of MythKeeper is free**, which is still an open decision ("Paid features"). Whether a full virtual tabletop counts as a generator or dice roller: **uncertain**, so ask.
- **For MythKeeper:** a neutral "Modern horror (d10 pools)" without clans or setting names is the safer start.

## Sources

- From the Roll20 compendium: [basic rolls](https://roll20.net/compendium/vtm/Basic%20rolls), [criticals](https://roll20.net/compendium/vtm/Criticals), [hunger](https://roll20.net/compendium/vtm/Hunger), [Rouse checks](https://roll20.net/compendium/vtm/Rouse%20checks%20and%20using%20the%20Blood), [willpower](https://roll20.net/compendium/vtm/Willpower), [damage](https://roll20.net/compendium/vtm/Damage), [impairment](https://roll20.net/compendium/vtm/Impairment)
- Secondary: [Alchemy help](https://help.alchemyrpg.com/en/articles/10159717-vampire-the-masquerade), [Storyteller system on Wikipedia](https://en.wikipedia.org/wiki/Storytelling_System)
- Rights: [Dark Pack agreement](https://www.paradoxinteractive.com/games/world-of-darkness/community/dark-pack-agreement)
