package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A formula of a sheet template, such as "2 + floor((@level - 1) / 4)".
 *
 * Grammar: numbers, @names, + - * /, brackets, one comparison (&lt; &lt;= &gt; &gt;= == !=, giving 1 or 0)
 * per bracket, and the functions floor, ceil, round (halves up), abs, min, max and if(test, then, else).
 *
 * The page has the same parser (formula.ts). Both run formula-cases.json: change them together.
 */
public final class Formula {

    static final int MAX_LENGTH = 500;
    static final int MAX_PARTS = 200;
    static final int MAX_DEPTH = 40;

    /** Beyond this, whole numbers are no longer exact enough to show. */
    private static final double MAX_RESULT = 1e15;

    private static final Pattern PART = Pattern.compile(
            "\\s*(?:(?<number>\\d{1,12}(?:\\.\\d{1,6})?)|@(?<name>[a-z][a-z0-9_]*)|(?<function>[a-z]+)"
                    + "|(?<symbol><=|>=|==|!=|[-+*/()<>,]))");

    /** A template's mistake, worded for the person writing it. */
    public static class InvalidFormulaException extends RuntimeException {
        InvalidFormulaException(String message) {
            super(message);
        }
    }

    /** The formula has no result for these values. */
    private static final class NoResultException extends RuntimeException {
        NoResultException() {
            super(null, null, false, false);
        }
    }

    private interface Node {
        double value(Function<String, Double> values);
    }

    private record Part(String kind, String text) {}

    private final Node root;
    private final Set<String> names;

    private Formula(Node root, Set<String> names) {
        this.root = root;
        this.names = names;
    }

    public static Formula parse(String text) {
        Parser parser = new Parser(split(text));
        Node root = parser.comparison(0);
        parser.end();
        return new Formula(root, parser.names);
    }

    /** The @names it uses, without the @. */
    public Set<String> names() {
        return names;
    }

    /** The result, or null when there is none: a division by zero, or a name without a value. */
    public Double evaluate(Function<String, Double> values) {
        try {
            double result = root.value(values);
            if (Double.isNaN(result) || Math.abs(result) > MAX_RESULT) {
                return null;
            }
            return result == 0 ? 0.0 : result; // never "-0"
        } catch (NoResultException ex) {
            return null;
        }
    }

    private static List<Part> split(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidFormulaException("The formula is empty");
        }
        if (text.length() > MAX_LENGTH) {
            throw new InvalidFormulaException("A formula can have at most " + MAX_LENGTH + " characters");
        }
        String input = text.strip();
        List<Part> parts = new ArrayList<>();
        Matcher matcher = PART.matcher(input);
        int position = 0;
        while (position < input.length()) {
            matcher.region(position, input.length());
            if (!matcher.lookingAt()) {
                throw new InvalidFormulaException("Can't read \"" + input.substring(position).strip() + "\"");
            }
            for (String kind : new String[] {"number", "name", "function", "symbol"}) {
                if (matcher.group(kind) != null) {
                    parts.add(new Part(kind, matcher.group(kind)));
                }
            }
            if (parts.size() > MAX_PARTS) {
                throw new InvalidFormulaException("The formula is too long");
            }
            position = matcher.end();
        }
        return parts;
    }

    private static final class Parser {

        private final List<Part> parts;
        private final Set<String> names = new LinkedHashSet<>();
        private int position = 0;

        Parser(List<Part> parts) {
            this.parts = parts;
        }

        Node comparison(int depth) {
            Node left = sum(depth);
            for (String symbol : new String[] {"<=", ">=", "==", "!=", "<", ">"}) {
                if (take(symbol)) {
                    Node right = sum(depth);
                    return values -> {
                        double a = left.value(values);
                        double b = right.value(values);
                        boolean holds = switch (symbol) {
                            case "<=" -> a <= b;
                            case ">=" -> a >= b;
                            case "==" -> a == b;
                            case "!=" -> a != b;
                            case "<" -> a < b;
                            default -> a > b;
                        };
                        return holds ? 1 : 0;
                    };
                }
            }
            return left;
        }

        private Node sum(int depth) {
            Node result = product(depth);
            while (true) {
                Node left = result;
                if (take("+")) {
                    Node right = product(depth);
                    result = values -> left.value(values) + right.value(values);
                } else if (take("-")) {
                    Node right = product(depth);
                    result = values -> left.value(values) - right.value(values);
                } else {
                    return result;
                }
            }
        }

        private Node product(int depth) {
            Node result = factor(depth);
            while (true) {
                Node left = result;
                if (take("*")) {
                    Node right = factor(depth);
                    result = values -> left.value(values) * right.value(values);
                } else if (take("/")) {
                    Node right = factor(depth);
                    result = values -> {
                        double a = left.value(values);
                        double b = right.value(values);
                        if (b == 0) {
                            throw new NoResultException();
                        }
                        return a / b;
                    };
                } else {
                    return result;
                }
            }
        }

        private Node factor(int depth) {
            if (depth >= MAX_DEPTH) {
                throw new InvalidFormulaException("The formula has too many brackets inside each other");
            }
            if (take("-")) {
                Node inner = factor(depth + 1);
                return values -> -inner.value(values);
            }
            if (take("(")) {
                Node inner = comparison(depth + 1);
                expect(")");
                return inner;
            }
            if (position == parts.size()) {
                throw new InvalidFormulaException("The formula stops too early");
            }
            Part part = parts.get(position++);
            return switch (part.kind()) {
                case "number" -> {
                    double number = Double.parseDouble(part.text());
                    yield values -> number;
                }
                case "name" -> {
                    names.add(part.text());
                    yield values -> {
                        Double value = values.apply(part.text());
                        if (value == null) {
                            throw new NoResultException();
                        }
                        return value;
                    };
                }
                case "function" -> function(part.text(), depth);
                default -> throw new InvalidFormulaException("Didn't expect \"" + part.text() + "\"");
            };
        }

        private Node function(String name, int depth) {
            if (!Set.of("floor", "ceil", "round", "abs", "min", "max", "if").contains(name)) {
                throw new InvalidFormulaException("Unknown word \"" + name + "\"; fields start with @");
            }
            expect("(");
            List<Node> arguments = new ArrayList<>();
            do {
                arguments.add(comparison(depth + 1));
            } while (take(","));
            expect(")");

            boolean countFits = switch (name) {
                case "min", "max" -> arguments.size() >= 2;
                case "if" -> arguments.size() == 3;
                default -> arguments.size() == 1;
            };
            if (!countFits) {
                throw new InvalidFormulaException(name + " takes " + switch (name) {
                    case "min", "max" -> "two or more values";
                    case "if" -> "three values: if(test, then, else)";
                    default -> "one value";
                });
            }
            Node first = arguments.getFirst();
            return switch (name) {
                case "floor" -> values -> Math.floor(first.value(values));
                case "ceil" -> values -> Math.ceil(first.value(values));
                case "round" -> values -> Math.floor(first.value(values) + 0.5);
                case "abs" -> values -> Math.abs(first.value(values));
                // Only the chosen side is worked out, so if(@x > 0, 10 / @x, 0) is safe.
                case "if" -> values -> arguments.get(first.value(values) != 0 ? 1 : 2).value(values);
                default -> values -> {
                    double result = first.value(values);
                    for (Node argument : arguments.subList(1, arguments.size())) {
                        double next = argument.value(values);
                        result = name.equals("min") ? Math.min(result, next) : Math.max(result, next);
                    }
                    return result;
                };
            };
        }

        private boolean take(String symbol) {
            if (position < parts.size() && parts.get(position).kind().equals("symbol")
                    && parts.get(position).text().equals(symbol)) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(String symbol) {
            if (!take(symbol)) {
                throw new InvalidFormulaException("Expected \"" + symbol + "\""
                        + (position < parts.size() ? " before \"" + parts.get(position).text() + "\"" : " at the end"));
            }
        }

        void end() {
            if (position < parts.size()) {
                throw new InvalidFormulaException("Didn't expect \"" + parts.get(position).text() + "\"");
            }
        }
    }
}
