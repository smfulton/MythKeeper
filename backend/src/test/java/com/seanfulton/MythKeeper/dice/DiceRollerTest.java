package com.seanfulton.MythKeeper.dice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

class DiceRollerTest {

    /** Hands out the given values in order, one per die. */
    private static DiceRoller rolling(Integer... values) {
        Deque<Integer> queue = new ArrayDeque<>(List.of(values));
        RandomGenerator fixed = new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int nextInt(int origin, int bound) {
                int value = queue.removeFirst();
                if (value < origin || value >= bound) {
                    throw new AssertionError("die value " + value + " outside [" + origin + ", " + bound + ")");
                }
                return value;
            }
        };
        return new DiceRoller(fixed);
    }

    @Test
    void singleDieWithModifier() {
        DiceRoll roll = rolling(14).roll("1d20+5");

        assertEquals(19, roll.total());
        assertEquals("1d20+5", roll.expression());
        assertEquals("1d20 [14] + 5", roll.breakdown());
    }

    @Test
    void countDefaultsToOne_spacesAndCaseIgnored_andNormalized() {
        DiceRoll roll = rolling(3).roll(" D6 + 02 ");

        assertEquals(5, roll.total());
        assertEquals("1d6+2", roll.expression());
    }

    @Test
    void edge_rollsTheFirstSingleDieOfThatSizeTwice() {
        assertEquals("2d20kh1+5", DiceRoller.withEdge("1d20 + 5", 20, true));
        assertEquals("2d20kl1-1", DiceRoller.withEdge("d20-1", 20, false));
        assertEquals("1d4+2d20kh1+1d20", DiceRoller.withEdge("1d4+1d20+1d20", 20, true));
        assertEquals("2d20+1d8", DiceRoller.withEdge("2d20+1d8", 20, true));
        assertThrows(BadRequestException.class, () -> DiceRoller.withEdge("1d20++5", 20, true));
    }

    @Test
    void doubleDice_leavesTheNumbers() {
        assertEquals("2d8+3", DiceRoller.withDoubleDice("1d8+3"));
        assertEquals("4d6+2d4-1", DiceRoller.withDoubleDice("2d6 + d4 - 1"));
        assertEquals("8d6kh6", DiceRoller.withDoubleDice("4d6kh3"));
        assertEquals("4", DiceRoller.withDoubleDice("4"));
        assertThrows(BadRequestException.class, () -> rolling().roll(DiceRoller.withDoubleDice("60d6")));
    }

    @Test
    void severalTermsAndSubtraction() {
        DiceRoll roll = rolling(4, 5, 2).roll("2d6+1d4-1");

        assertEquals(10, roll.total());
        assertEquals("2d6 [4, 5] + 1d4 [2] - 1", roll.breakdown());
    }

    @Test
    void advantage_keepsHighest_andShowsDroppedDie() {
        DiceRoll roll = rolling(3, 17).roll("2d20kh1");

        assertEquals(17, roll.total());
        assertEquals("2d20kh1 [~3~, 17]", roll.breakdown());
    }

    @Test
    void disadvantage_keepsLowest() {
        assertEquals(3, rolling(3, 17).roll("2d20kl1").total());
    }

    @Test
    void abilityScore_4d6DropLowest() {
        DiceRoll roll = rolling(6, 1, 4, 5).roll("4d6kh3");

        assertEquals(15, roll.total());
        assertEquals("4d6kh3 [6, ~1~, 4, 5]", roll.breakdown());
    }

    @Test
    void percentileDie() {
        DiceRoll roll = rolling(73).roll("d%");

        assertEquals(73, roll.total());
        assertEquals("1d100", roll.expression());
    }

    @Test
    void realRandomness_staysInRange() {
        DiceRoller roller = new DiceRoller();
        for (int i = 0; i < 500; i++) {
            int total = roller.roll("3d6").total();
            assertTrue(total >= 3 && total <= 18, "3d6 gave " + total);
        }
    }

    @Test
    void badExpressions_areBadRequests() {
        DiceRoller roller = rolling();
        for (String bad : List.of("", "d", "1d", "2d1", "0d6", "1d20++5", "1d20 5", "abc", "1d6kh0", "2d6kh3",
                "101d6", "1d1001", "99999999999d6", "100d6+100d6+1d6", "10001")) {
            assertThrows(BadRequestException.class, () -> roller.roll(bad), bad);
        }
    }

    @Test
    void command_splitsExpressionsAndLabel() {
        assertEquals(command("Perception check", "1d20+5"), DiceRoller.parseCommand("1d20 + 5 Perception check"));
        assertEquals(command("deception", "2d20kh1"), DiceRoller.parseCommand("2d20kh1 deception"));
        assertEquals(command("Perception", "1d20"), DiceRoller.parseCommand("Perception"));
        assertEquals(command(null, "1d20"), DiceRoller.parseCommand("   "));
        assertEquals(command(null, "d8"), DiceRoller.parseCommand("d8"));
    }

    @Test
    void command_severalExpressions_shareTheLabel() {
        assertEquals(command("Attack", "1d20+5", "1d20+5"), DiceRoller.parseCommand("1d20+5 1d20+5 Attack"));
        assertEquals(command(null, "1d20+5", "1d8+3"), DiceRoller.parseCommand("1d20+5 1d8+3"));
    }

    @Test
    void command_repeat() {
        assertEquals(command("Goblins", "1d20+5", "1d20+5", "1d20+5"), DiceRoller.parseCommand("3x1d20+5 Goblins"));
        assertEquals(command(null, "1d20", "1d20", "2d6", "2d6"), DiceRoller.parseCommand("2x1d20 2X2d6"));
    }

    @Test
    void command_labelMayStartWithANumber() {
        assertEquals(command("3 goblins", "1d20"), DiceRoller.parseCommand("1d20 3 goblins"));
    }

    @Test
    void command_brokenDice_isKeptSoRollReportsIt() {
        assertEquals(command(null, "2d"), DiceRoller.parseCommand("2d"));
        assertEquals(command("attack", "1d20++5"), DiceRoller.parseCommand("1d20++5 attack"));
        assertEquals(command(null, "1d20", "2d"), DiceRoller.parseCommand("1d20 2d"));
        assertEquals(command(null, "3x"), DiceRoller.parseCommand("3x"));
        assertThrows(BadRequestException.class, () -> rolling().rollAll(DiceRoller.parseCommand("1d20 2d").expressions()));
    }

    @Test
    void command_tooManyRolls_isBadRequest() {
        assertThrows(BadRequestException.class, () -> DiceRoller.parseCommand("11x1d20"));
        assertThrows(BadRequestException.class, () -> DiceRoller.parseCommand("6x1d20 5x1d6"));
        assertThrows(BadRequestException.class, () -> DiceRoller.parseCommand("0x1d20"));
        assertEquals(10, DiceRoller.parseCommand("5x1d20 5x1d6").expressions().size());
    }

    @Test
    void inlineRolls_areFoundInOrder_andLimited() {
        assertEquals(List.of("1d20+5", "1d8+3"), DiceRoller.inlineExpressions("I swing [[ 1d20+5 ]] for [[1d8+3]]!"));
        assertEquals(List.of(), DiceRoller.inlineExpressions("no rolls [here]"));
        assertThrows(BadRequestException.class, () -> DiceRoller.inlineExpressions("[[d4]]".repeat(11)));
    }

    @Test
    void rollAll_checksEveryExpressionBeforeRolling() {
        // No die values are available: rolling "1d6" before checking "2d" would fail with a
        // different exception.
        assertThrows(BadRequestException.class, () -> rolling().rollAll(List.of("1d6", "2d")));
    }

    @Test
    void detail_recordsEveryDie() {
        DiceRoll roll = rolling(3, 17).roll("2d20kh1+5");

        DiceRoll.RollTerm dice = roll.terms().get(0);
        assertEquals("dice", dice.type());
        assertEquals(20, dice.sides());
        assertEquals("kh1", dice.keep());
        assertEquals(17, dice.value());
        assertEquals(List.of(new DiceRoll.Die(3, false, null, null), new DiceRoll.Die(17, true, null, null)), dice.dice());

        DiceRoll.RollTerm modifier = roll.terms().get(1);
        assertEquals("number", modifier.type());
        assertEquals(5, modifier.value());
        assertEquals(1, modifier.sign());
        assertNull(roll.outcome());
    }

    @Test
    void coinAndD12() {
        assertEquals(2, rolling(2).roll("1d2").total());
        assertEquals(12, rolling(12).roll("d12").total());
    }

    private static DiceRoller.Command command(String label, String... expressions) {
        return new DiceRoller.Command(List.of(expressions), label);
    }
}
