package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** A template as it is written in JSON. {@link CompiledTemplate} checks that it makes sense. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SheetDefinition(List<Section> sections, Map<String, List<Rank>> ranks, Roles roles) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Section(String key, String label, List<Field> fields) {}

    /**
     * Key, type and label are for every field; the rest depends on the type.
     *
     * @param shared   other players may see it
     * @param fallback what formulas use while the field is empty; 0 without it
     * @param signed shown with its sign, as "+3"
     * @param suggestions offered while typing; any other text is fine too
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
            List<String> suggestions
    ) {}

    /** A column of a list: TEXT, LONG_TEXT, NUMBER or CHECKBOX. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Column(
            String key, FieldType type, String label, Double min, Double max, Boolean decimals,
            Boolean signed, List<String> suggestions
    ) {}

    /** How well a character knows a skill, and the formula of what that adds. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rank(String key, String label, String bonus) {}

    /** The fields that play a part the rest of the app knows, whatever the game. All optional. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Roles(String hp, String defense, String speed, String initiative, String summary) {}
}
