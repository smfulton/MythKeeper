# Powered by the Apocalypse style (moves)

Part of the [review of other systems](README.md) (5.6). Checked 2026-12-19. This is a family of games; **Dungeon World** stands for it here, as it is open and closest to what MythKeeper does. † = not confirmed in a source read for this review.

## What the sheet holds

- **Playbook** (a class), look†, and bonds or ties with other characters†.
- **Four to six stats**†, mostly −1 to +3. Dungeon World has six scores with a modifier from −3 to +3, in its own bands.
- **Moves:** the basic ones everybody has and those of the playbook. Text, often with a roll.
- **Harm:** Dungeon World has hit points (the class's number + the Constitution score) and armor that lowers damage. Many others have a short track of harm that fills up†.
- **Debilities:** six ticks, each −1 to one modifier.
- **Experience and level**, gear with tags and weight, and a load.

## Dice and outcomes

- **2d6 + stat, in three bands:** 10 or more, 7 to 9, 6 or less. No target number, and only players roll.
- A 6 or less gives 1 experience in Dungeon World.
- **Forward** (+1 to the next roll) and **ongoing** (+1 to all). **Hold:** points a move gives, spent later.
- Damage is the class's die.
- Some newer games roll 3d6 and keep two for advantage and disadvantage†.

## Counted in play and on rests

| When | What |
|---|---|
| In play | Hit points or harm, experience, hold, forward, ammunition and rations |
| Make camp | Half the maximum hit points; a ration |
| Level up | With experience of the level + 7, which is then paid |

## Conditions

Debilities as ticks. Other games in the family have named conditions to tick†.

## Roles

| Role | Filled by |
|---|---|
| `hp` | Hit points in Dungeon World. A harm track that fills up: nothing |
| `defense` | Armor, as the number it takes off damage |
| `speed`, `initiative` | Nothing: the game has no turns or rounds |
| `summary` | `Level {level} · {race} {class}` |
| `conditions` | A list, if wanted; debilities work better as tracks |

## Mapping to today's engine

**Fits**
- **The bands:** `2d6 + @str_mod` with three `outcomes`, 1 experience on a miss and `forward` set back to 0. Tested. So result bands already work on a sheet.
- The modifier's bands: an `ABILITY` with nested `if`s. Tested.
- Damage with the class's die (`die`), making camp as a rest (`change: ceil(@hp_max / 2)`; check the rounding), debilities as tracks used in the modifiers.
- Basic moves as `CALCULATED` fields with a label and a roll.

**With a workaround**
- The same three outcomes are repeated for every stat and move.
- A move that can be rolled with any stat: roll the stat, and say in the chat which move it is.
- Armor: the player subtracts it before typing the damage.

**Missing**
- **Outcomes in a list**, so that moves a player writes down also say 10+, 7–9 or 6−.
- Choosing a stat when rolling.
- 3d6 keeping two as advantage: the engine only doubles a *single* die.
- `hp` for harm that counts up, in the other games of the family.

## Rights

*Not legal advice.*

- **Dungeon World**'s text is under **Creative Commons Attribution 3.0** (its repository says so, and notes material from the 5.1 SRD, which is CC BY 4.0). Credit the authors. The licence says nothing about trademarks or software.
- **"Powered by the Apocalypse"** is a name and a policy of Apocalypse World's authors, not a licence. Their policy page couldn't be read (a certificate error). A mirrored letter says that using the name is free and optional, and that the logo is given on request: **uncertain**, read the policy before using the name.
- Every other game in the family has its own rights. The moves' texts are the part that is protected.
- **For MythKeeper:** "Fantasy moves (2d6)", based on Dungeon World with its attribution. Names of moves and the bands, no text of moves; players write those themselves.

## Sources

- Dungeon World SRD: [playing the game](https://www.dungeonworldsrd.com/playing-the-game/), [character creation](https://www.dungeonworldsrd.com/character-creation/), [moves](https://www.dungeonworldsrd.com/moves/)
- [Powered by the Apocalypse](https://en.wikipedia.org/wiki/Powered_by_the_Apocalypse) and [Apocalypse World](https://en.wikipedia.org/wiki/Apocalypse_World) on Wikipedia
- Rights: [Dungeon World's licence](https://github.com/Sagelt/Dungeon-World/blob/master/LICENSE), [mirrored letter on the name](https://pbta.gplusarchive.online/?p=19209); not readable: `apocalypse-world.com/pbta/policy`
