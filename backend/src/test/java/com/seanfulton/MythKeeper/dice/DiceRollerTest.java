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
    void command_splitsExpressionAndLabel() {
        assertEquals(new DiceRoller.Command("1d20+5", "Perception check"), DiceRoller.parseCommand("1d20 + 5 Perception check"));
        assertEquals(new DiceRoller.Command("2d20kh1", "deception"), DiceRoller.parseCommand("2d20kh1 deception"));
        assertEquals(new DiceRoller.Command("1d20", "Perception"), DiceRoller.parseCommand("Perception"));
        assertEquals(new DiceRoller.Command("1d20", null), DiceRoller.parseCommand("   "));
        assertEquals(new DiceRoller.Command("2d", null), DiceRoller.parseCommand("2d"));
        assertEquals(new DiceRoller.Command("1d20++5", null), DiceRoller.parseCommand("1d20++5 attack"));
        DiceRoller.Command noLabel = DiceRoller.parseCommand("d8");
        assertEquals("d8", noLabel.expression());
        assertNull(noLabel.label());
    }
}
