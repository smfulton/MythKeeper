package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.List;
import java.util.Map;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.ConditionList;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Roles;

/**
 * What a character's sheet says about the parts the rest of the app knows, whatever the game: for
 * tokens and the party view. Works on values that fit the template (SheetValues#read).
 */
public final class SheetRoles {

    private static final Roles NONE = new Roles(null, null, null, null, null, null);

    private final CompiledTemplate template;
    private final Map<String, Object> values;
    private final Roles roles;

    public SheetRoles(CompiledTemplate template, Map<String, Object> values) {
        this.template = template;
        this.values = values;
        this.roles = template.definition().roles() == null ? NONE : template.definition().roles();
    }

    /** A number with what the sheet calls it; the value is null while the sheet has none. */
    public record Amount(String label, Double value) {}

    /**
     * @param current null while it isn't filled in
     * @param max     null without one
     * @param buffer  what losses come out of first; null when the game has no such thing
     */
    public record Hp(Field field, Double current, Double max, Amount buffer) {}

    public boolean hasHp() {
        return roles.hp() != null;
    }

    /** Null when the template has no such role. */
    public Hp hp() {
        if (!hasHp()) {
            return null;
        }
        Field field = template.fields().get(roles.hp());
        Map<?, ?> saved = values.get(field.key()) instanceof Map<?, ?> resource ? resource : Map.of();
        Double max = field.maxFormula() != null
                ? template.compute(values).get(field.key() + "_max") : number(saved.get("max"));
        return new Hp(field, number(saved.get("current")), max, field.buffer() == null ? null : amount(field.buffer()));
    }

    /** Null when the template has no such role. */
    public Amount defense() {
        return roles.defense() == null ? null : amount(roles.defense());
    }

    private Amount amount(String key) {
        Field field = template.fields().get(key);
        Double value = field.type() == FieldType.CALCULATED
                ? template.compute(values).get(key) : number(values.get(key));
        return new Amount(field.label(), value == null ? field.fallback() : value);
    }

    private static Double number(Object value) {
        return value instanceof Number number ? Double.valueOf(number.doubleValue()) : null;
    }

    // --- Conditions ---

    public boolean hasConditions() {
        return roles.conditions() != null;
    }

    /** Null when the template has no such role. */
    public ConditionList conditionList() {
        return roles.conditions();
    }

    public Field conditionField() {
        return template.fields().get(roles.conditions().list());
    }

    /** Whether other players may see the conditions of a character that isn't theirs. */
    public boolean conditionsArePublic() {
        return template.isPublic(roles.conditions().list());
    }

    /** As they are in the list, with every column. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> conditionRows() {
        return values.get(roles.conditions().list()) instanceof List<?> rows ? (List<Map<String, Object>>) rows : List.of();
    }

    /** The way tokens write them: "Prone", or "Poisoned (3)" with the rounds left. Each once. */
    public List<String> conditionNames() {
        return conditionRows().stream()
                .filter(row -> row.get(roles.conditions().name()) instanceof String)
                .map(row -> {
                    Double rounds = rounds(row);
                    return row.get(roles.conditions().name()) + (rounds == null ? "" : " (" + rounds.longValue() + ")");
                })
                .distinct()
                .toList();
    }

    private Double rounds(Map<String, Object> row) {
        return roles.conditions().rounds() == null ? null : number(row.get(roles.conditions().rounds()));
    }

    /** The character's turn has ended: one round less, and what has run out goes. Returns whether anything changed. */
    public boolean endTurn() {
        boolean changed = false;
        SheetPlay play = new SheetPlay(template, values);
        // From the end, so that a row that goes doesn't move the ones still to come.
        for (int row = conditionRows().size() - 1; row >= 0; row--) {
            Double rounds = rounds(conditionRows().get(row));
            if (rounds == null) {
                continue;
            }
            if (rounds <= 1) {
                play.removeRow(conditionField(), row);
            } else {
                play.changeCell(conditionField(),
                        CompiledTemplate.column(conditionField(), roles.conditions().rounds()), row, -1);
            }
            changed = true;
        }
        return changed;
    }
}
