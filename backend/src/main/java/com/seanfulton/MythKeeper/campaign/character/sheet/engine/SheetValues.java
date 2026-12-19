package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Column;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;

/**
 * Checks a character's values against its template. Values are what JSON gives: numbers, strings,
 * booleans, maps and lists; null is an empty field.
 */
public final class SheetValues {

    static final int MAX_TEXT = 200;
    static final int MAX_LONG_TEXT = 20_000;
    static final int MAX_ROWS = 200;
    /** What the race and class columns hold. */
    private static final int MAX_PROFILE_TEXT = 100;
    private static final double MAX_NUMBER = 1e9;

    private SheetValues() {}

    /**
     * The stored values that the template still has a field for and that still fit it, so that a
     * character keeps working after its template changed.
     */
    public static Map<String, Object> read(CompiledTemplate template, Map<String, Object> stored) {
        Map<String, Object> values = new LinkedHashMap<>();
        template.fields().forEach((key, field) -> {
            if (stored.get(key) == null || field.type() == FieldType.CALCULATED) {
                return;
            }
            try {
                Object value = check(template, field, stored.get(key));
                if (value != null) {
                    values.put(key, value);
                }
            } catch (BadRequestException ex) {
                // It was saved for an older version of the field: empty now.
            }
        });
        return values;
    }

    /**
     * The place of the saved row that is the same as the one on the page, or -1. Rows have no key,
     * and may have moved.
     */
    public static int rowLike(CompiledTemplate template, Field list, Map<String, Object> values, Map<String, Object> shown) {
        // Read like a saved one, so that equal numbers are equal.
        return check(template, list, List.of(shown)) instanceof List<?> given && values.get(list.key()) instanceof List<?> rows
                ? rows.indexOf(given.getFirst()) : -1;
    }

    /** The value as it is stored, or null for an empty field. Throws when it doesn't fit the field. */
    public static Object check(CompiledTemplate template, Field field, Object value) {
        if (field.type() == FieldType.CALCULATED) {
            throw new BadRequestException(field.label() + " is calculated and can't be set");
        }
        if (value == null) {
            return null;
        }
        return switch (field.type()) {
            case NUMBER, TEXT, LONG_TEXT, CHECKBOX -> {
                Object simple = simple(field.label(), field.type(), field.min(), field.max(), field.decimals(), value);
                if (field.type() == FieldType.TEXT && field.profile() != null
                        && simple instanceof String text && text.length() > MAX_PROFILE_TEXT) {
                    throw new BadRequestException(field.label() + " can have at most " + MAX_PROFILE_TEXT + " characters");
                }
                yield simple;
            }
            case ABILITY -> number(field.label(), field.min(), field.max(), false, value);
            case TRACK -> {
                Number ticked = number(field.label(), 0.0, field.boxes().doubleValue(), false, value);
                yield ticked.doubleValue() == 0 ? null : ticked;
            }
            case SKILL -> {
                if (template.ranksOf(field).stream().noneMatch(rank -> rank.key().equals(value))) {
                    throw new BadRequestException(field.label() + " doesn't have that rank");
                }
                yield value;
            }
            case RESOURCE -> resource(field, value);
            case LIST -> list(field, value);
            case CALCULATED -> null;
        };
    }

    private static Object resource(Field field, Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            throw wrongKind(field.label());
        }
        Map<String, Object> resource = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            boolean current = "current".equals(entry.getKey());
            if (!current && !"max".equals(entry.getKey())) {
                throw wrongKind(field.label());
            }
            if (entry.getValue() == null) {
                continue;
            }
            if (!current && field.maxFormula() != null) {
                throw new BadRequestException("The maximum of " + field.label() + " is calculated and can't be set");
            }
            // Current may be above the maximum: the maximum can drop, and some games allow it.
            Double min = current && field.min() != null ? field.min() : Double.valueOf(0);
            resource.put(current ? "current" : "max", number(field.label(), min, null, false, entry.getValue()));
        }
        return resource.isEmpty() ? null : resource;
    }

    private static Object list(Field field, Object value) {
        if (!(value instanceof List<?> rows)) {
            throw wrongKind(field.label());
        }
        if (rows.size() > MAX_ROWS) {
            throw new BadRequestException(field.label() + " can have at most " + MAX_ROWS + " rows");
        }
        List<Object> result = new ArrayList<>();
        for (Object item : rows) {
            if (!(item instanceof Map<?, ?> cells)) {
                throw wrongKind(field.label());
            }
            // Cells of columns the template doesn't have (any more) are dropped, and so are empty rows.
            Map<String, Object> row = new LinkedHashMap<>();
            for (Column column : field.columns()) {
                Object cell = cells.get(column.key());
                Object checked = cell == null ? null : simple(field.label() + ", " + column.label(),
                        column.type(), column.min(), column.max(), column.decimals(), cell);
                if (checked != null) {
                    row.put(column.key(), checked);
                }
            }
            if (!row.isEmpty()) {
                result.add(row);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private static Object simple(String label, FieldType type, Double min, Double max, Boolean decimals, Object value) {
        return switch (type) {
            case NUMBER -> number(label, min, max, Boolean.TRUE.equals(decimals), value);
            case CHECKBOX -> {
                if (!(value instanceof Boolean ticked)) {
                    throw wrongKind(label);
                }
                yield ticked ? Boolean.TRUE : null;
            }
            default -> {
                // PostgreSQL can't store a zero character.
                if (!(value instanceof String text) || text.indexOf('\0') >= 0) {
                    throw wrongKind(label);
                }
                int limit = type == FieldType.TEXT ? MAX_TEXT : MAX_LONG_TEXT;
                if (text.strip().length() > limit) {
                    throw new BadRequestException(label + " can have at most " + limit + " characters");
                }
                yield text.isBlank() ? null : text.strip();
            }
        };
    }

    private static Number number(String label, Double min, Double max, boolean decimals, Object value) {
        if (!(value instanceof Number given)) {
            throw wrongKind(label);
        }
        double number = given.doubleValue();
        if (Double.isNaN(number) || Math.abs(number) > MAX_NUMBER) {
            throw new BadRequestException(label + " is too large");
        }
        boolean whole = number == Math.rint(number);
        if (!whole && !decimals) {
            throw new BadRequestException(label + " has to be a whole number");
        }
        if (min != null && number < min) {
            throw new BadRequestException(label + " has to be at least " + show(min));
        }
        if (max != null && number > max) {
            throw new BadRequestException(label + " can be at most " + show(max));
        }
        if (whole) {
            return (long) number;
        }
        return number;
    }

    private static String show(double number) {
        return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
    }

    private static BadRequestException wrongKind(String label) {
        return new BadRequestException(label + " has the wrong kind of value");
    }
}
