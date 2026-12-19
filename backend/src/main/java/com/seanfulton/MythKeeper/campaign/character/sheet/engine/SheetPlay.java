package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Column;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Effect;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Outcome;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rest;

/**
 * Changes a character's values the way play does: losses and gains that stop at the ends, rests, and
 * what rolls lead to. Works on values that fit the template (SheetValues#read) and changes that map.
 */
public final class SheetPlay {

    private final CompiledTemplate template;
    private final Map<String, Object> values;

    public SheetPlay(CompiledTemplate template, Map<String, Object> values) {
        this.template = template;
        this.values = values;
    }

    /**
     * One thing a rest gives back.
     *
     * @param column for a list: the column that changes, in this row
     * @param label  the field, or what the row is called
     */
    public record Recovery(String field, String column, Integer row, String label, double from, double to) {}

    /** Whether the field, or with a column the cells of a list, can be changed without editing the sheet. */
    public static boolean inPlay(Field field, Column column) {
        if (column != null) {
            return Boolean.TRUE.equals(column.play());
        }
        return field.type() == FieldType.RESOURCE || field.type() == FieldType.TRACK || Boolean.TRUE.equals(field.play());
    }

    /** Adds to a resource, a track or a number, and stops at its ends. Losses come out of a buffer first. */
    public void change(Field field, double by) {
        double left = by;
        if (by < 0 && field.buffer() != null) {
            Field buffer = template.fields().get(field.buffer());
            double taken = Math.min(number(buffer), -by);
            if (taken > 0) {
                put(buffer, number(buffer) - taken);
                left += taken;
            }
        }
        double lowest = lowest(field);
        double from = number(field);
        double to = within(from, from + left, lowest, highest(field));
        if (to == from) {
            return;
        }
        put(field, to);
        if (field.clears() != null && from <= lowest && to > lowest) {
            field.clears().forEach(values::remove);
        }
    }

    /** The same for a cell in a row of a list. */
    public void changeCell(Field list, Column column, int row, double by) {
        double from = cell(list, column, row);
        putCell(list, column, row, within(from, from + by, lowest(column), highest(list, column, row)));
    }

    /** What a roll led to. Every formula uses the values from before it. */
    public void apply(Outcome outcome, int total, int natural) {
        if (outcome.effects() == null) {
            return;
        }
        Map<String, Double> numbers = template.withResult(values, total, natural);
        Map<Field, Double> changes = new LinkedHashMap<>();
        for (Effect effect : outcome.effects()) {
            Field field = template.fields().get(effect.field());
            double from = number(field);
            Double to = target(effect, numbers, from, lowest(field), highest(field));
            if (to != null) {
                changes.put(field, to - from);
            }
        }
        changes.forEach(this::change);
    }

    /** What the rest gives back now. What it wouldn't change is left out. */
    public List<Recovery> recoveries(Rest rest) {
        Map<String, Double> numbers = template.numbers(values);
        List<Recovery> recoveries = new ArrayList<>();
        for (Effect effect : rest.recover()) {
            Field field = template.fields().get(effect.field());
            if (field.type() != FieldType.LIST) {
                double from = number(field);
                Double to = target(effect, numbers, from, lowest(field), highest(field));
                if (to != null && to != from) {
                    recoveries.add(new Recovery(field.key(), null, null, field.label(), from, to));
                }
                continue;
            }
            Column column = CompiledTemplate.column(field, effect.column());
            List<Map<String, Object>> rows = rows(field);
            for (int row = 0; row < rows.size(); row++) {
                if (!chosen(effect, rows.get(row))) {
                    continue;
                }
                double from = cell(field, column, row);
                Double to = target(effect, numbers, from, lowest(column), highest(field, column, row));
                if (to != null && to != from) {
                    recoveries.add(new Recovery(
                            field.key(), column.key(), row, rowName(field, rows.get(row)), from, to));
                }
            }
        }
        return recoveries;
    }

    /** Gives back one of the things that {@link #recoveries} named. */
    public void recover(Recovery recovery) {
        Field field = template.fields().get(recovery.field());
        if (recovery.row() == null) {
            put(field, recovery.to());
        } else {
            putCell(field, CompiledTemplate.column(field, recovery.column()), recovery.row(), recovery.to());
        }
    }

    /** The number it becomes, or null when nothing says so: a formula without a result, or no maximum. */
    private Double target(Effect effect, Map<String, Double> numbers, double from, double lowest, Double highest) {
        if (effect.to() == null && effect.change() == null) {
            return highest == null ? null : Double.valueOf(Math.max(from, highest));
        }
        Double result = template.evaluate(effect.to() == null ? effect.change() : effect.to(), numbers);
        if (result == null) {
            return null;
        }
        return within(from, effect.to() == null ? from + result : result, lowest, highest);
    }

    /** Stops at the ends. What is already beyond one stays there rather than being pulled back. */
    private static double within(double from, double to, double lowest, Double highest) {
        if (to < from) {
            return Math.max(to, Math.min(from, lowest));
        }
        return highest == null ? to : Math.min(to, Math.max(from, highest));
    }

    private static boolean chosen(Effect effect, Map<String, Object> row) {
        return effect.where() == null || row.get(effect.where()) instanceof String text
                && effect.is().stream().anyMatch(text::equalsIgnoreCase);
    }

    private static String rowName(Field list, Map<String, Object> row) {
        return list.columns().stream()
                .filter(column -> column.type() == FieldType.TEXT)
                .map(column -> (String) row.get(column.key()))
                .filter(Objects::nonNull)
                .findFirst().orElse(list.label());
    }

    // --- One value ---

    private double number(Field field) {
        Object value = values.get(field.key());
        if (value instanceof Map<?, ?> resource) {
            value = resource.get("current");
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return field.fallback() == null ? 0 : field.fallback();
    }

    private static double lowest(Field field) {
        if (field.min() != null) {
            return field.min();
        }
        return field.type() == FieldType.NUMBER ? Double.NEGATIVE_INFINITY : 0;
    }

    /** Null when nothing stops it. */
    private Double highest(Field field) {
        return switch (field.type()) {
            case TRACK -> field.boxes().doubleValue();
            case RESOURCE -> {
                if (field.maxFormula() != null) {
                    yield template.compute(values).get(field.key() + "_max");
                }
                yield values.get(field.key()) instanceof Map<?, ?> resource && resource.get("max") instanceof Number max
                        ? Double.valueOf(max.doubleValue()) : null;
            }
            default -> field.max();
        };
    }

    /** Sets the number, or the current one of a resource. */
    private void put(Field field, double number) {
        Object value = number;
        if (field.type() == FieldType.RESOURCE) {
            Map<Object, Object> resource = new LinkedHashMap<>();
            if (values.get(field.key()) instanceof Map<?, ?> saved) {
                resource.putAll(saved);
            }
            resource.put("current", number);
            value = resource;
        }
        putValue(field, value);
    }

    /** Sets the field to anything that fits it; null empties it. */
    public void putValue(Field field, Object value) {
        Object checked = SheetValues.check(template, field, value);
        if (checked == null) {
            values.remove(field.key());
        } else {
            values.put(field.key(), checked);
        }
    }

    // --- Rows of a list ---

    public void addRow(Field list, Map<String, Object> row) {
        List<Map<String, Object>> rows = new ArrayList<>(rows(list));
        rows.add(row);
        putValue(list, rows);
    }

    public void removeRow(Field list, int row) {
        List<Map<String, Object>> rows = new ArrayList<>(rows(list));
        rows.remove(row);
        putValue(list, rows);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> rows(Field list) {
        return values.get(list.key()) instanceof List<?> rows ? (List<Map<String, Object>>) rows : List.of();
    }

    private double cell(Field list, Column column, int row) {
        return rows(list).get(row).get(column.key()) instanceof Number number ? number.doubleValue() : 0;
    }

    private static double lowest(Column column) {
        return column.min() == null ? Double.NEGATIVE_INFINITY : column.min();
    }

    private Double highest(Field list, Column column, int row) {
        Object max = column.maxColumn() == null ? null : rows(list).get(row).get(column.maxColumn());
        return max instanceof Number number ? Double.valueOf(number.doubleValue()) : column.max();
    }

    private void putCell(Field list, Column column, int row, double number) {
        List<Map<String, Object>> rows = new ArrayList<>(rows(list));
        Map<String, Object> changed = new LinkedHashMap<>(rows.get(row));
        changed.put(column.key(), number);
        rows.set(row, changed);
        putValue(list, rows);
    }
}
