package com.seanfulton.MythKeeper.campaign.loot.dto;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

/** Where loot is: with a character, in a treasure (GMs only), or with neither id in the party's stash. */
public record LootHolder(
        @PublicId(PlayerCharacter.class) Long characterId,
        @PublicId(LootTreasure.class) Long treasureId
) {

    public static final LootHolder STASH = new LootHolder(null, null);
}
