package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.Map;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition;

/**
 * A character's sheet as the caller may see it.
 *
 * @param values   by field key; empty fields are left out
 * @param computed every value the sheet works out, by name; null where there is no result
 * @param partial  only what any member may see: fields are missing from the template, the values and computed
 */
public record SheetResponse(
        String characterId,
        String characterName,
        String campaignId,
        String campaignName,
        String summary,
        Template template,
        Map<String, Object> values,
        Map<String, Double> computed,
        boolean editable,
        boolean partial
) {

    public record Template(String id, String name, int version, SheetDefinition definition) {}
}
