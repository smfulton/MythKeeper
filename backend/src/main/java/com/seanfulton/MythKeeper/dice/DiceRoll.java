package com.seanfulton.MythKeeper.dice;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The outcome of one roll.
 *
 * @param expression the dice expression as rolled, normalized (e.g. "2d20kh1+5")
 * @param total      the final result
 * @param breakdown  each term with its dice, e.g. "2d20kh1 [17, ~3~] + 5"; a die wrapped in ~ was dropped
 * @param terms      each term with every die rolled, for drawing the dice
 * @param outcome    what the result means in the game, when a sheet's roll says so ("Failure"); null otherwise
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DiceRoll(String expression, int total, String breakdown, List<RollTerm> terms, String outcome) {

    public DiceRoll withOutcome(String text) {
        return new DiceRoll(expression, total, breakdown, terms, text);
    }

    /**
     * One term of a roll: dice ({@code type = "dice"}: count, sides, keep, dice) or a
     * number ({@code type = "number"}: value). {@code sign} is 1 or -1.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RollTerm(String type, int sign, Integer count, Integer sides, String keep, Integer value, List<Die> dice) {

        static RollTerm number(int sign, int value) {
            return new RollTerm("number", sign, null, null, null, value, null);
        }

        static RollTerm dice(int sign, int count, int sides, String keep, int value, List<Die> dice) {
            return new RollTerm("dice", sign, count, sides, keep, value, dice);
        }
    }

    /**
     * One die. {@code exploded} and {@code success} are reserved for other game systems
     * (exploding dice, success counting) and left out when null.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Die(int value, boolean kept, Boolean exploded, Boolean success) {

        static Die of(int value, boolean kept) {
            return new Die(value, kept, null, null);
        }
    }
}
