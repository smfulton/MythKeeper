package com.seanfulton.MythKeeper.campaign.loot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;

public interface LootTreasureRepository extends JpaRepository<LootTreasure, Long> {

    List<LootTreasure> findByCampaignOrderByNameAscIdAsc(Campaign campaign);

    Optional<LootTreasure> findByIdAndCampaign(Long id, Campaign campaign);

    long countByCampaign(Campaign campaign);

    /** With everything still in it, which the database deletes. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from LootTreasure t where t.id = :id")
    void remove(@Param("id") Long id);
}
