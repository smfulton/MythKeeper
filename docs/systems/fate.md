# Fate

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19 against the SRD, mainly Fate Condensed. † = not confirmed in a source read for this review.

## What the sheet holds

- **Aspects:** about five short texts (high concept, trouble and others†).
- **Skills** on a ladder: one at +4, two at +3, three at +2, four at +1 and the rest at 0. Fate Accelerated uses approaches instead†.
- **Stunts:** texts; three are free, more cost refresh.
- **Refresh** (3 to start with) and **fate points**.
- **Stress:** a physical and a mental track of one-point boxes: 3, 4 or 6, depending on Physique and Will.
- **Consequences:** a mild, a moderate and a severe one, which take 2, 4 and 6. Texts that count as aspects.
- **No level** and no equipment list.

## Dice and outcomes

- **Four Fate dice** (−1, 0 or +1 each) + skill, so −4 to +4, named on the ladder: Good is +3, Great is +4.
- Compared with a number or another roll: fail, tie, succeed, or **succeed with style** at 3 or more above.
- **After the roll**, a fate point invokes an aspect: +2, or roll all four again.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Fate points, stress, consequences, free invokes on aspects |
| End of a scene | All stress goes |
| A full scene, a session, a breakthrough | A treated mild, moderate and severe consequence |
| Start of a session | Fate points go up to the refresh |

## Conditions

None as such: consequences and aspects of the situation do that work.

## Roles

| Role | Filled by |
|---|---|
| `hp` | **Nothing that fits well.** Stress fills up, there are two tracks, and a full track isn't "down": consequences come first |
| `defense`, `speed` | Nothing: defending is a roll, and distance is in zones† |
| `initiative` | Nothing in Condensed, where whoever acted chooses who is next |
| `summary` | `{high_concept}` |
| `conditions` | Consequences, as a list |

## Mapping to today's engine

**Fits**
- Skills as a `SKILL` with the ladder as `ranks` ("Good", bonus 3): that shows the word and adds the number.
- The name of the result, through `outcomes`. At most 12, which covers −2 to +8 and one more.
- Aspects and consequences as public texts, stunts as a list, fate points as a `RESOURCE`, and "end of scene" and "new session" as rests.

**With a workaround**
- The dice: `4d3 - 8 + @fight` has exactly the chances of four Fate dice. Tested. It looks odd in the chat.
- Stress boxes: a `RESOURCE` of boxes *left* with a `maxFormula`. As `hp` it even shows tokens hurt, but "down" comes too early.

**Missing**
- Real Fate dice (`4dF`) with + and − faces.
- A track whose number of boxes is a formula.
- Doing something with a roll afterwards: +2 or again, for a fate point.
- A turn order without numbers. Initiative can be switched off, and the order is then kept in the conversation.

## Rights

*Not legal advice.*

- The SRDs of Fate Core, Accelerated and Condensed are under **Creative Commons Attribution 3.0** on the official licensing page. (One search result said 4.0 for Core; the official page is followed here.)
- Required: the attribution paragraph from that page. Core and Accelerated share one, Condensed has its own. The page says nothing about software.
- **Fate** is a trademark of Evil Hat Productions. The "Powered by Fate" logo may be used with its text and without changes. The Fate Core font, with the dice symbols, needs a credit line; drawing our own + and − faces avoids it.
- **For MythKeeper:** the best of the eight to name and describe. "Fate Condensed style", with the attribution next to the template and on the legal page (X.18); check the trademark text when building.

## Sources

- Fate SRD: [dice and the ladder](https://fate-srd.com/fate-core/taking-action-dice-ladder), [four outcomes](https://fate-srd.com/fate-core/four-outcomes), [Condensed: getting started](https://fate-srd.com/fate-condensed/getting-started), [Condensed: rolling](https://fate-srd.com/fate-condensed/taking-action-rolling-dice); from search excerpts: [stress, consequences and turn order](https://fate-srd.com/fate-condensed/challenges-conflicts-and-contests), [introduction](https://fate-srd.com/fate-condensed/introduction)
- Rights: [official licensing](https://fate-srd.com/official-licensing-fate), [Creative Commons](https://fate-srd.com/official-licensing-fate/cc)
