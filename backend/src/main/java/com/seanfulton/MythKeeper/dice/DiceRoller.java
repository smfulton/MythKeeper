package com.seanfulton.MythKeeper.dice;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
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
 *
 * A "/roll" command can hold several expressions ("1d20+5 1d20+5"), repeats ("3x1d20+5")
 * and a label after them; chat text can hold inline rolls ("I swing [[1d20+5]]").
 */
@Component
public class DiceRoller {

    public static final int MAX_DICE_PER_TERM = 100;

    public static final int MAX_TOTAL_DICE = 200;

    public static final int MAX_SIDES = 1000;

    public static final int MAX_TERMS = 20;

    public static final int MAX_CONSTANT = 10_000;

    /** Rolls per command, and inline rolls per chat message. */
    public static final int MAX_ROLLS = 10;

    private static final String TERM = "(?:\\d*d(?:\\d+|%)(?:k[hl]\\d+)?|\\d+)";

    /**
     * The next expression in a command, with an optional repeat ("3x"), ending at a space or
     * the end of the text.
     */
    private static final Pattern NEXT_EXPRESSION = Pattern.compile(
            "\\s*(?:(\\d+)x)?([+-]?\\s*" + TERM + "(?:\\s*[+-]\\s*" + TERM + ")*)(?=\\s|$)", Pattern.CASE_INSENSITIVE);

    /** A word made only of dice characters, with a digit and a "d", "%" or "x": a typo, not a label. */
    private static final Pattern DICE_LIKE = Pattern.compile("^(?=.*\\d)(?=.*[dx%])[0-9dkhlx%+-]+$", Pattern.CASE_INSENSITIVE);

    /** An inline roll in chat text: [[1d20+5]]. */
    private static final Pattern INLINE_ROLL = Pattern.compile("\\[\\[(.*?)]]");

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

    /** The expressions of a "/roll" command and the label typed after them, e.g. "1d20+5 1d20+5 Attack". */
    public record Command(List<String> expressions, String label) {

        public Command {
            expressions = List.copyOf(expressions);
        }
    }

    /**
     * Splits "/roll" text into expressions and an optional label. Each expression must have
     * dice in it, so a label can start with a number ("1d20 3 goblins"). With no expression
     * ("" or "Perception"), rolls 1d20. A word that looks like broken dice ("2d", "3x") is
     * kept as an expression so that {@link #roll} reports it.
     */
    public static Command parseCommand(String text) {
        String input = text == null ? "" : text.strip();
        List<String> expressions = new ArrayList<>();
        Matcher matcher = NEXT_EXPRESSION.matcher(input);
        int position = 0;

        while (position < input.length()) {
            matcher.region(position, input.length());
            if (!matcher.lookingAt() || !matcher.group(2).toLowerCase(Locale.ROOT).contains("d")) {
                break;
            }
            int repeat = matcher.group(1) == null ? 1 : parseBounded(matcher.group(1), MAX_ROLLS, "Repeat count");
            if (repeat < 1 || expressions.size() + repeat > MAX_ROLLS) {
                throw new BadRequestException("Roll between 1 and " + MAX_ROLLS + " times per command");
            }
            String expression = matcher.group(2).replaceAll("\\s+", "");
            for (int i = 0; i < repeat; i++) {
                expressions.add(expression);
            }
            position = matcher.end();
        }

        String rest = input.substring(position).strip();
        String firstWord = rest.split("\\s+", 2)[0];
        if (DICE_LIKE.matcher(firstWord).matches()) {
            // Looks like dice but isn't valid ("2d", "1d20++5", "3x"): let roll() report it.
            expressions.add(firstWord);
            rest = rest.substring(firstWord.length()).strip();
        }
        if (expressions.isEmpty()) {
            expressions.add("1d20");
        }
        return new Command(expressions, rest.isEmpty() ? null : rest);
    }

    /** The contents of each [[...]] in chat text, in order. */
    public static List<String> inlineExpressions(String text) {
        List<String> found = new ArrayList<>();
        Matcher matcher = INLINE_ROLL.matcher(text == null ? "" : text);
        while (matcher.find()) {
            found.add(matcher.group(1).strip());
        }
        if (found.size() > MAX_ROLLS) {
            throw new BadRequestException("At most " + MAX_ROLLS + " inline rolls per message");
        }
        return found;
    }

    /** Chat text with each [[...]] replaced by its result, for places that only hold plain text: "17 (1d20+5)". */
    public static String withResults(String text, List<DiceRoll> rolls) {
        Iterator<DiceRoll> next = rolls.iterator();
        return INLINE_ROLL.matcher(text).replaceAll(match -> {
            DiceRoll roll = next.next();
            return Matcher.quoteReplacement(roll.total() + " (" + roll.expression() + ")");
        });
    }

    /** Rolls every expression of a command. */
    public List<DiceRoll> rollAll(List<String> expressions) {
        // Check every expression first, so one typo rolls nothing.
        expressions.forEach(DiceRoller::parse);
        return expressions.stream().map(this::roll).toList();
    }

    /** Throws BadRequestException when the expression can't be rolled. */
    public static void check(String expression) {
        parse(expression);
    }

    /**
     * The expression with its first single die of that many sides rolled twice, keeping the highest
     * (advantage) or lowest: "1d20+5" becomes "2d20kh1+5". Without such a die it stays the same.
     */
    public static String withEdge(String expression, int sides, boolean advantage) {
        List<Term> terms = new ArrayList<>(parse(expression));
        for (int i = 0; i < terms.size(); i++) {
            Term term = terms.get(i);
            if (term.sides() == sides && term.count() == 1 && term.direction() > 0) {
                terms.set(i, new Term(1, 2, sides, advantage ? "h" : "l", 1, 0));
                break;
            }
        }
        return format(terms);
    }

    /** The expression with twice as many dice and the same numbers: "1d8+3" becomes "2d8+3". */
    public static String withDoubleDice(String expression) {
        return format(parse(expression).stream()
                .map(term -> term.sides() == 0 ? term : new Term(
                        term.direction(), term.count() * 2, term.sides(), term.keepMode(), term.keep() * 2, 0))
                .toList());
    }

    /** One validated term: a constant (sides == 0) or count dice of `sides` sides. */
    private record Term(int direction, int count, int sides, String keepMode, int keep, int constant) {}

    public DiceRoll roll(String expression) {
        // Read and check the whole expression before rolling anything.
        List<Term> terms = parse(expression);

        int total = 0;
        List<String> parts = new ArrayList<>();
        List<DiceRoll.RollTerm> detail = new ArrayList<>();
        for (Term term : terms) {
            String part;
            int value;
            if (term.sides() == 0) {
                value = term.constant();
                part = String.valueOf(value);
                detail.add(DiceRoll.RollTerm.number(term.direction(), value));
            } else {
                int[] rolls = new int[term.count()];
                for (int i = 0; i < rolls.length; i++) {
                    rolls[i] = random.nextInt(1, term.sides() + 1);
                }
                boolean[] kept = keptDice(rolls, term.keep(), "l".equals(term.keepMode()));

                value = 0;
                List<String> shown = new ArrayList<>();
                List<DiceRoll.Die> dice = new ArrayList<>();
                for (int i = 0; i < rolls.length; i++) {
                    dice.add(DiceRoll.Die.of(rolls[i], kept[i]));
                    if (kept[i]) {
                        value += rolls[i];
                        shown.add(String.valueOf(rolls[i]));
                    } else {
                        shown.add("~" + rolls[i] + "~");
                    }
                }
                part = label(term) + " [" + String.join(", ", shown) + "]";
                String keep = term.keepMode() == null ? null : "k" + term.keepMode() + term.keep();
                detail.add(DiceRoll.RollTerm.dice(term.direction(), term.count(), term.sides(), keep, value, dice));
            }

            boolean first = parts.isEmpty();
            boolean negative = term.direction() < 0;
            parts.add((first ? (negative ? "-" : "") : (negative ? " - " : " + ")) + part);
            total += term.direction() * value;
        }

        return new DiceRoll(format(terms), total, String.join("", parts), detail, null);
    }

    private static String format(List<Term> terms) {
        StringBuilder normalized = new StringBuilder();
        for (Term term : terms) {
            if (term.direction() < 0) {
                normalized.append('-');
            } else if (!normalized.isEmpty()) {
                normalized.append('+');
            }
            normalized.append(term.sides() == 0 ? String.valueOf(term.constant()) : label(term));
        }
        return normalized.toString();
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
                + "\". Try something like 1d20+5, 2d6, 4d6kh3, 2d20kh1 or 3x1d20+5.");
    }
}
