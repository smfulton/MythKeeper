package com.seanfulton.MythKeeper.dice;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

/**
 * Parses and rolls dice expressions on the server, so nobody can fake a result.
 *
 * Grammar: terms joined by + or -, where a term is a number or NdS with an optional
 * keep suffix: khK keeps the K highest dice, klK the K lowest. N defaults to 1 and
 * "d%" means d100. Examples: "d20", "1d20+5", "2d6+1d4-1", "2d20kh1" (advantage),
 * "4d6kh3" (ability scores).
 */
@Component
public class DiceRoller {

    public static final int MAX_DICE_PER_TERM = 100;

    public static final int MAX_TOTAL_DICE = 200;

    public static final int MAX_SIDES = 1000;

    public static final int MAX_TERMS = 20;

    public static final int MAX_CONSTANT = 10_000;

    private static final String TERM = "(?:\\d*d(?:\\d+|%)(?:k[hl]\\d+)?|\\d+)";

    /** A whole expression at the start of the text, ending at a space or the end of the text. */
    private static final Pattern LEADING_EXPRESSION = Pattern.compile(
            "^\\s*([+-]?\\s*" + TERM + "(?:\\s*[+-]\\s*" + TERM + ")*)(?=\\s|$)", Pattern.CASE_INSENSITIVE);

    /** Text made only of dice characters with a digit in it: a typo, not a label. */
    private static final Pattern DICE_LIKE = Pattern.compile("^(?=.*\\d)[0-9dkhl%+-]+$", Pattern.CASE_INSENSITIVE);

    private static final Pattern TERM_PATTERN = Pattern.compile(
            "([+-])?(?:(\\d*)d(\\d+|%)(?:k([hl])(\\d+))?|(\\d+))", Pattern.CASE_INSENSITIVE);

    private final RandomGenerator random;

    public DiceRoller() {
        this(new SecureRandom());
    }

    /** For tests: a predictable source of dice. */
    public DiceRoller(RandomGenerator random) {
        this.random = random;
    }

    /** An expression plus the label typed after it, e.g. "1d20+5 Perception". */
    public record Command(String expression, String label) {}

    /**
     * Splits "/roll" text into the expression and an optional label. With no expression
     * ("" or "Perception"), rolls 1d20.
     */
    public static Command parseCommand(String text) {
        String input = text == null ? "" : text.strip();
        Matcher matcher = LEADING_EXPRESSION.matcher(input);
        if (matcher.find()) {
            String label = input.substring(matcher.end()).strip();
            return new Command(matcher.group(1).replaceAll("\\s+", ""), label.isEmpty() ? null : label);
        }
        String first = input.split("\\s+", 2)[0];
        if (DICE_LIKE.matcher(first).matches()) {
            // Looks like dice but isn't valid ("2d", "1d20++5"): let roll() report it.
            return new Command(first, null);
        }
        return new Command("1d20", input.isEmpty() ? null : input);
    }

    /** One validated term: a constant (sides == 0) or count dice of `sides` sides. */
    private record Term(int direction, int count, int sides, String keepMode, int keep, int constant) {}

    public DiceRoll roll(String expression) {
        // Read and check the whole expression before rolling anything.
        List<Term> terms = parse(expression);

        int total = 0;
        List<String> parts = new ArrayList<>();
        for (Term term : terms) {
            String part;
            int value;
            if (term.sides() == 0) {
                value = term.constant();
                part = String.valueOf(value);
            } else {
                int[] rolls = new int[term.count()];
                for (int i = 0; i < rolls.length; i++) {
                    rolls[i] = random.nextInt(1, term.sides() + 1);
                }
                boolean[] kept = keptDice(rolls, term.keep(), "l".equals(term.keepMode()));

                value = 0;
                List<String> shown = new ArrayList<>();
                for (int i = 0; i < rolls.length; i++) {
                    if (kept[i]) {
                        value += rolls[i];
                        shown.add(String.valueOf(rolls[i]));
                    } else {
                        shown.add("~" + rolls[i] + "~");
                    }
                }
                part = label(term) + " [" + String.join(", ", shown) + "]";
            }

            boolean first = parts.isEmpty();
            boolean negative = term.direction() < 0;
            parts.add((first ? (negative ? "-" : "") : (negative ? " - " : " + ")) + part);
            total += term.direction() * value;
        }

        StringBuilder normalized = new StringBuilder();
        for (Term term : terms) {
            if (term.direction() < 0) {
                normalized.append('-');
            } else if (!normalized.isEmpty()) {
                normalized.append('+');
            }
            normalized.append(term.sides() == 0 ? String.valueOf(term.constant()) : label(term));
        }

        return new DiceRoll(normalized.toString(), total, String.join("", parts));
    }

    private static String label(Term term) {
        return term.count() + "d" + term.sides() + (term.keepMode() == null ? "" : "k" + term.keepMode() + term.keep());
    }

    private static List<Term> parse(String expression) {
        // Spaces are fine around + and -, nowhere else ("1d20 5" must not become "1d205").
        String compact = expression == null ? ""
                : expression.strip().replaceAll("\\s*([+-])\\s*", "$1").toLowerCase(Locale.ROOT);
        if (compact.isEmpty() || compact.chars().anyMatch(Character::isWhitespace)) {
            throw invalid(expression);
        }

        Matcher matcher = TERM_PATTERN.matcher(compact);
        List<Term> terms = new ArrayList<>();
        int position = 0;
        int dice = 0;

        while (position < compact.length()) {
            if (!matcher.find(position) || matcher.start() != position) {
                throw invalid(expression);
            }
            String sign = matcher.group(1);
            if (sign == null && !terms.isEmpty()) {
                throw invalid(expression); // two terms with no + or - between them
            }
            if (terms.size() == MAX_TERMS) {
                throw new BadRequestException("Too many terms (max " + MAX_TERMS + ")");
            }
            int direction = "-".equals(sign) ? -1 : 1;

            if (matcher.group(6) != null) {
                terms.add(new Term(direction, 0, 0, null, 0, parseBounded(matcher.group(6), MAX_CONSTANT, "Number")));
            } else {
                int count = matcher.group(2).isEmpty() ? 1 : parseBounded(matcher.group(2), MAX_DICE_PER_TERM, "Dice count");
                int sides = "%".equals(matcher.group(3)) ? 100 : parseBounded(matcher.group(3), MAX_SIDES, "Sides");
                if (count < 1 || sides < 2) {
                    throw new BadRequestException("Dice need at least 1 die and 2 sides");
                }
                dice += count;
                if (dice > MAX_TOTAL_DICE) {
                    throw new BadRequestException("Too many dice (max " + MAX_TOTAL_DICE + ")");
                }
                String keepMode = matcher.group(4);
                int keep = keepMode == null ? count : parseBounded(matcher.group(5), count, "Keep count");
                if (keep < 1) {
                    throw new BadRequestException("Keep at least 1 die");
                }
                terms.add(new Term(direction, count, sides, keepMode, keep, 0));
            }
            position = matcher.end();
        }
        return terms;
    }

    /** Marks which dice count: the `keep` highest (or lowest), ties broken by roll order. */
    private static boolean[] keptDice(int[] rolls, int keep, boolean lowest) {
        boolean[] kept = new boolean[rolls.length];
        if (keep >= rolls.length) {
            Arrays.fill(kept, true);
            return kept;
        }
        Integer[] order = new Integer[rolls.length];
        for (int i = 0; i < rolls.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> lowest ? Integer.compare(rolls[a], rolls[b]) : Integer.compare(rolls[b], rolls[a]));
        for (int i = 0; i < keep; i++) {
            kept[order[i]] = true;
        }
        return kept;
    }

    private static int parseBounded(String digits, int max, String what) {
        // Compare as text first so a huge number can't overflow.
        String trimmed = digits.replaceFirst("^0+(?=\\d)", "");
        if (trimmed.length() > String.valueOf(max).length() || Integer.parseInt(trimmed) > max) {
            throw new BadRequestException(what + " must be at most " + max);
        }
        return Integer.parseInt(trimmed);
    }

    private static BadRequestException invalid(String expression) {
        return new BadRequestException("Can't read the dice \"" + expression
                + "\". Try something like 1d20+5, 2d6, 4d6kh3 or 2d20kh1.");
    }
}
