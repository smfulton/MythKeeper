package com.seanfulton.MythKeeper.campaign.map.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

public interface CampaignMapRepository extends JpaRepository<CampaignMap, Long> {

    @EntityGraph(attributePaths = {"location", "createdBy"})
    List<CampaignMap> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"location", "createdBy"})
    Optional<CampaignMap> findByIdAndCampaign(Long id, Campaign campaign);
}
