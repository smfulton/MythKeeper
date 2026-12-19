# Pathfinder 2e style

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19 against the remastered rules. † = not confirmed in a source read for this review.

## What the sheet holds

- **Profile:** ancestry, background†, class, level (1 to 20†).
- **Six attributes as modifiers** (+4), no longer as scores†.
- **Proficiency in almost everything:** Perception, saves, skills, attacks, armor, spells. A rank adds 0 (untrained), or the level + 2, 4, 6 or 8 (trained to legendary).
- **Combat:** AC, hit points, three saves, weapons, shield†, speed.
- **Spells and focus spells**, with slots by rank and a focus pool of at most 3.
- **Feats and features**, a long list. **Inventory** counted in Bulk†.
- **Hero points**, at most 3.

## Dice and outcomes

- d20 + modifier against a DC, with **four degrees**: 10 or more above is a critical success, 10 or more below a critical failure. A natural 20 or 1 moves the result one step up or down.
- A **critical hit doubles the damage**, so also what is added to the dice. (The rule on exactly how to double wasn't read.)
- **Multiple attack penalty:** −5 and −10 on the second and later attacks of a turn; −4 and −8 with an agile weapon.
- **Fortune and misfortune:** roll twice, keep the higher or the lower.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Hit points, temporary hit points, focus points, spell slots, hero points, dying (dead at 4), wounded, doomed |
| End of a turn | Frightened goes down by 1; persistent damage is rolled, then a DC 15 flat check may end it |
| Refocus, 10 minutes | 1 focus point |
| A night's rest, with daily preparations | Hit points: Constitution modifier (at least 1) × level; focus points, slots; doomed and drained go down by 1 |

## Conditions

Many have a **value** (frightened 2, clumsy 1) that lowers rolls and DCs. Only some count down by themselves, and some at other moments than the end of a turn.

## Roles

| Role | Filled by |
|---|---|
| `hp` | Hit points, buffer temporary hit points |
| `defense` | AC |
| `speed` | Speed |
| `initiative` | `1d20 + @perception`. Another skill, such as Stealth, can be called for: the dice are then typed in the tracker |
| `summary` | `Level {level} · {ancestry} {class}` |
| `conditions` | The list; its value has no place of its own |

## Mapping to today's engine

**Fits**
- Ranks: a `SKILL` with the bonuses `@level + 2` to `@level + 8` and nothing for untrained. Tested: level 5, trained, +4 gives `1d20+11`.
- Hit points, slots, focus and hero points as `RESOURCE`s; the night's rest with `change: max(1, @con) * @level`; Refocus as a second "rest".
- The recovery check: a `TRACK` "Dying" whose roll has four `outcomes` that change dying and wounded. Tested.
- Fortune and misfortune with `"advantage": 20`, though the buttons say advantage.

**With a workaround**
- Degrees of success: the sheet doesn't know the DC, so the GM compares, as in 5e.
- Multiple attack penalty: two more columns typed by hand, each with its own roll.
- Frightened fits `rounds` by chance: it counts down at the end of the turn and goes at 0. Other values go in the name ("Drained 2") and are changed by editing.
- Wounded rises by itself only through the recovery roll, not through healing.

**Missing**
- Critical damage that doubles the total. `DOUBLE_DICE` leaves the modifier single, and the button appears on a natural 20 only, not on 10 above the AC.
- A value per condition, and conditions that change other numbers.
- Asking for a DC when rolling, with a step up or down on a natural 20 or 1.
- Adding up a list column (Bulk), and columns that are calculated.
- Ties in initiative go to the enemies here; the tracker puts player characters first.

## Rights

*Not legal advice.*

- The remastered rules are published under the **ORC licence**: rules marked as Licensed Material may be reused with the ORC notice. Trademarks, setting, characters and art are Reserved Material and not included.
- Using the name **Pathfinder** needs another licence. The free Compatibility License allows its logos in printed and electronic **books** only; the Fan Content Policy is for things that aren't RPG material and can't be combined with the ORC. Neither clearly covers an app: **uncertain**.
- Paizo's site refuses automated reading, so this comes from search excerpts of its pages. Read them in a browser before building.
- **For MythKeeper:** a neutral name such as "Ranked d20 fantasy", with field names and formulas only. If Licensed Material is ever copied, add the ORC notice. No logo, no setting names.

## Sources

- Archives of Nethys: [checks and proficiency](https://2e.aonprd.com/Rules.aspx?ID=2278), [degree of success](https://2e.aonprd.com/Rules.aspx?ID=2286), [multiple attack penalty](https://2e.aonprd.com/Rules.aspx?ID=2289), [dying](https://2e.aonprd.com/Rules.aspx?ID=2319), [hero points](https://2e.aonprd.com/Rules.aspx?ID=2333), [initiative](https://2e.aonprd.com/Rules.aspx?ID=2421), [conditions](https://2e.aonprd.com/Conditions.aspx), [Strike](https://2e.aonprd.com/Actions.aspx?ID=2306); from search excerpts: [rest](https://2e.aonprd.com/Rules.aspx?ID=472), [focus spells](https://2e.aonprd.com/Rules.aspx?ID=2228)
- Paizo, from search excerpts: [licences](https://paizo.com/licenses/), [ORC](https://paizo.com/orclicense), [Compatibility License FAQ](https://paizo.com/licenses/compatibility/faq), [Fan Content Policy](https://paizo.com/licenses/fancontent)
