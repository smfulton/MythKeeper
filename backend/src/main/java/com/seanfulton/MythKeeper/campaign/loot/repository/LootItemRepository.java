package com.seanfulton.MythKeeper.campaign.loot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootItem;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;

public interface LootItemRepository extends JpaRepository<LootItem, Long> {

    /** Makes sure there is a row to lock. Two at once: the second waits for the first. */
    @Modifying
    @Query(value = "insert into party_loot (campaign_id) values (:campaign) on conflict do nothing", nativeQuery = true)
    void ensureLockRow(@Param("campaign") Long campaignId);

    /** Until the transaction ends, every other change to this campaign's loot waits. Read what to change after this. */
    @Query(value = "select campaign_id from party_loot where campaign_id = :campaign for update", nativeQuery = true)
    Long lockLoot(@Param("campaign") Long campaignId);

    List<LootItem> findByCampaignOrderByNameAscIdAsc(Campaign campaign);

    /** For players: nothing that is still in a treasure. */
    List<LootItem> findByCampaignAndTreasureIsNullOrderByNameAscIdAsc(Campaign campaign);

    Optional<LootItem> findByIdAndCampaign(Long id, Campaign campaign);

    List<LootItem> findByCharacterOrderByNameAscIdAsc(PlayerCharacter character);

    List<LootItem> findByTreasureOrderByNameAscIdAsc(LootTreasure treasure);

    long countByCampaignAndTreasureIsNull(Campaign campaign);

    long countByCampaignAndTreasureIsNotNull(Campaign campaign);

    /** The same thing with the same holder, to put more with. Null matches null. */
    @Query("""
            select i from LootItem i
            where i.campaign = :campaign and i.name = :name
              and i.notes is not distinct from :notes and i.gmNotes is not distinct from :gmNotes
              and i.character.id is not distinct from :character and i.treasure.id is not distinct from :treasure
            order by i.id
            """)
    List<LootItem> findSame(
            @Param("campaign") Campaign campaign, @Param("name") String name, @Param("notes") String notes,
            @Param("gmNotes") String gmNotes, @Param("character") Long characterId, @Param("treasure") Long treasureId);
}
