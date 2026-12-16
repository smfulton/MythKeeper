package com.seanfulton.MythKeeper.campaign.map.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

public interface CampaignMapRepository extends JpaRepository<CampaignMap, Long> {

    @EntityGraph(attributePaths = {"location", "createdBy"})
    List<CampaignMap> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"location", "createdBy"})
    Optional<CampaignMap> findByIdAndCampaign(Long id, Campaign campaign);

    /**
     * The map, locked until the transaction ends: token numbers come from its counters, so two
     * GMs adding tokens at once take turns instead of colliding on a number.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from CampaignMap m where m.id = :id and m.campaign = :campaign")
    Optional<CampaignMap> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);
}
