package com.seanfulton.MythKeeper.campaign.screen.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;

public interface TableScreenRepository extends JpaRepository<TableScreen, Long> {

    Optional<TableScreen> findByCampaign(Campaign campaign);

    Optional<TableScreen> findByCampaignId(Long campaignId);

    boolean existsByCampaign(Campaign campaign);

    /** With its campaign, for callers outside a transaction. */
    @Query("select s from TableScreen s join fetch s.campaign where s.code = :code")
    Optional<TableScreen> findByCode(@Param("code") String code);
}
