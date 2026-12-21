package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

/**
 * The GM's change to many tokens at once, a selection or a group: a fireball, a heal, "all frightened".
 *
 * @param damage           taken off HP (not below 0), or null
 * @param heal             added to HP (not above max, counting from 0), or null; not with damage
 * @param halfIds          those of the tokens that saved: half the damage, rounded down
 * @param addConditions    added where a token hasn't them yet
 * @param removeConditions taken off, whatever rounds they had left
 */
public record BulkTokenRequest(
        List<String> tokenIds,
        Integer damage,
        Integer heal,
        List<String> halfIds,
        List<String> addConditions,
        List<String> removeConditions
) {}
