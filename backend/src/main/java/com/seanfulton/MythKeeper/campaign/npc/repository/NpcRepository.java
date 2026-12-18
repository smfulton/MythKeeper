package com.seanfulton.MythKeeper.campaign.npc.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;

public interface NpcRepository extends JpaRepository<Npc, Long> {

    /** Alphabetical; author and location are fetched in the same query to avoid N+1 lookups. */
    @EntityGraph(attributePaths = {"createdBy", "location"})
    List<Npc> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"createdBy", "location"})
    List<Npc> findByCampaignAndVisibilityOrderByNameAsc(Campaign campaign, Visibility visibility);

    @EntityGraph(attributePaths = {"createdBy", "location"})
    Optional<Npc> findByIdAndCampaign(Long id, Campaign campaign);

    Optional<Npc> findByPublicIdAndCampaign(String publicId, Campaign campaign);
}
