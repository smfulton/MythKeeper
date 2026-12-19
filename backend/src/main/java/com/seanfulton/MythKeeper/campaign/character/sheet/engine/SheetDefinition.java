package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** A template as it is written in JSON. {@link CompiledTemplate} checks that it makes sense. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SheetDefinition(
        List<Section> sections, Map<String, List<Rank>> ranks, Roles roles, Rolls rolls, List<Rest> rests) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Section(String key, String label, List<Field> fields) {}

    /**
     * Key, type and label are for every field; the rest depends on the type.
     *
     * @param shared   other players may see it
     * @param fallback what formulas use while the field is empty; 0 without it
     * @param signed shown with its sign, as "+3"
     * @param suggestions offered while typing; any other text is fine too
     * @param roll     what a click on it rolls
     * @param play     changed during play without editing the sheet; resources and tracks always are
     * @param buffer   for a resource: the number field that losses come out of first
     * @param amounts  for a resource: changed by a typed amount instead of one by one
     * @param clears   for a resource: the tracks that are emptied when it rises from its minimum
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Field(
            String key,
            FieldType type,
            String label,
            ProfileField profile,
            @JsonProperty("public") Boolean shared,
            Double min,
            Double max,
            Boolean decimals,
            @JsonProperty("default") Double fallback,
            String modifier,
            String base,
            String ranks,
            String maxFormula,
            Integer boxes,
            List<Column> columns,
            String formula,
            Boolean signed,
            List<String> suggestions,
            Roll roll,
            Boolean play,
            String buffer,
            Amounts amounts,
            List<String> clears
    ) {}

    /** What the two buttons next to a typed amount say, e.g. "Damage" and "Heal". */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Amounts(String lose, String gain) {}

    /**
     * A column of a list: TEXT, LONG_TEXT, NUMBER or CHECKBOX.
     *
     * @param play      a number that is counted up and down during play
     * @param maxColumn the column with the most this one can be in play
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Column(
            String key, FieldType type, String label, Double min, Double max, Boolean decimals,
            Boolean signed, List<String> suggestions, Roll roll, Boolean play, String maxColumn
    ) {}

    /**
     * A roll into the live chat.
     *
     * @param dice   dice, numbers and @names joined by + and -; in a list also @row.column
     * @param label  what the chat calls it, the field's label without it; in a list it can hold {columns}
     * @param damage for an attack in a list: the column of the damage that follows
     * @param die    the text field with the dice to choose from; the chosen one is @die in the dice
     * @param when   a formula: while it gives 0 this can't be rolled
     * @param anytime also without a live session
     * @param outcomes what the result does to the sheet: the first one that fits
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Roll(
            String dice, String label, String damage,
            String die, String when, Boolean anytime, List<Outcome> outcomes
    ) {}

    /**
     * What a roll leads to. Its formulas can use @total and @natural, the kept die of the first dice.
     *
     * @param when always fits without it
     * @param text told with the roll
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Outcome(String when, String text, List<Effect> effects) {}

    /**
     * A change of one field, or of one column in a list's rows. With neither {@code to} nor
     * {@code change} it goes up to its maximum.
     *
     * @param to     a formula of what it becomes
     * @param change a formula of what is added
     * @param where  for a list: the text column that has to hold one of {@code is}; every row without it
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Effect(String field, String column, String to, String change, String where, List<String> is) {}

    /**
     * A rest, or whatever the game calls a pause that gives things back.
     *
     * @param rolls fields whose roll is offered with it
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rest(String key, String label, List<Effect> recover, List<String> rolls) {}

    /** How well a character knows a skill, and the formula of what that adds. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rank(String key, String label, String bonus) {}

    /** The fields that play a part the rest of the app knows, whatever the game. All optional. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Roles(
            String hp, String defense, String speed, String initiative, String summary, ConditionList conditions) {}

    /**
     * Where the sheet keeps the character's conditions.
     *
     * @param list   the list, changed during play
     * @param name   its column with what the condition is called
     * @param rounds its column with how many of the character's own turns are left; null: nothing counts down
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ConditionList(String list, String name, String rounds) {}

    /**
     * The game's rules for every roll of the sheet.
     *
     * @param advantage sides of the die that advantage and disadvantage roll twice; null: the game has neither
     * @param critical  null: attacks have no critical hits
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rolls(Integer advantage, Critical critical) {}

    /** An attack is critical when a kept die of its first dice shows {@code from} or more. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Critical(Integer from, CriticalDamage damage) {}

    public enum CriticalDamage {
        /** Twice as many dice, the same numbers added. */
        DOUBLE_DICE
    }
}
