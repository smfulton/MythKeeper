package com.seanfulton.MythKeeper.campaign.loot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;

public interface LootCurrencyRepository extends JpaRepository<LootCurrency, Long> {

    List<LootCurrency> findByCampaignOrderByIdAsc(Campaign campaign);

    Optional<LootCurrency> findByIdAndCampaign(Long id, Campaign campaign);

    /** With its empty purses, which the database deletes. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from LootCurrency c where c.id = :id")
    void remove(@Param("id") Long id);
}
