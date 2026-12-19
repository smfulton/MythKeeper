package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.List;
import java.util.Map;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;

/**
 * A character in the party view, for someone who may change it. {@code defense}, {@code hp} and
 * {@code conditions} are null when its template has no such role; changes to the latter two go
 * through the sheet's play requests, with this template and these fields.
 */
public record PartyMemberResponse(
        String characterId,
        String characterName,
        String campaignId,
        Template template,
        String summary,
        SheetRoles.Amount defense,
        SheetRoles.Hp hp,
        Conditions conditions,
        List<Rest> rests
) {

    public record Template(String id, String name, int version) {}

    /**
     * @param name   the column with what a condition is called
     * @param rounds the column with the rounds left; null when the sheet has none
     * @param rows   as they are on the sheet
     */
    public record Conditions(Field field, String name, String rounds, List<Map<String, Object>> rows) {}

    public record Rest(String key, String label) {}
}
