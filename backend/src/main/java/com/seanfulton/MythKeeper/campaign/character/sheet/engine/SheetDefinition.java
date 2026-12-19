package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** A template as it is written in JSON. {@link CompiledTemplate} checks that it makes sense. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SheetDefinition(List<Section> sections, Map<String, List<Rank>> ranks, Roles roles, Rolls rolls) {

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
            Roll roll
    ) {}

    /** A column of a list: TEXT, LONG_TEXT, NUMBER or CHECKBOX. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Column(
            String key, FieldType type, String label, Double min, Double max, Boolean decimals,
            Boolean signed, List<String> suggestions, Roll roll
    ) {}

    /**
     * A roll into the live chat.
     *
     * @param dice   dice, numbers and @names joined by + and -; in a list also @row.column
     * @param label  what the chat calls it, the field's label without it; in a list it can hold {columns}
     * @param damage for an attack in a list: the column of the damage that follows
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Roll(String dice, String label, String damage) {}

    /** How well a character knows a skill, and the formula of what that adds. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rank(String key, String label, String bonus) {}

    /** The fields that play a part the rest of the app knows, whatever the game. All optional. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Roles(String hp, String defense, String speed, String initiative, String summary) {}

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
