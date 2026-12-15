package com.seanfulton.MythKeeper.dice;

/**
 * The outcome of one roll.
 *
 * @param expression the dice expression as rolled, normalized (e.g. "2d20kh1+5")
 * @param total      the final result
 * @param breakdown  each term with its dice, e.g. "2d20kh1 [17, ~3~] + 5"; a die wrapped in ~ was dropped
 */
public record DiceRoll(String expression, int total, String breakdown) {}
