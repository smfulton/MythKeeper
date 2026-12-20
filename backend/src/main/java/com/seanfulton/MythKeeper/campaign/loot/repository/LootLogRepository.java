package com.seanfulton.MythKeeper.campaign.loot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootLogEntry;

public interface LootLogRepository extends JpaRepository<LootLogEntry, Long> {

    List<LootLogEntry> findTop100ByCampaignOrderByIdDesc(Campaign campaign);

    /** Only the newest are kept. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            delete from loot_log where campaign_id = :campaign and id <= (
                select id from loot_log where campaign_id = :campaign order by id desc offset 100 limit 1)
            """, nativeQuery = true)
    void prune(@Param("campaign") Long campaignId);
}
