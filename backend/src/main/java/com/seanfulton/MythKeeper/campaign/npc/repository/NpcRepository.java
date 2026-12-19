package com.seanfulton.MythKeeper.campaign.npc.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;

import jakarta.persistence.LockModeType;

public interface NpcRepository extends JpaRepository<Npc, Long> {

    /** Alphabetical; author and location are fetched in the same query to avoid N+1 lookups. */
    @EntityGraph(attributePaths = {"createdBy", "location", "image"})
    List<Npc> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"createdBy", "location", "image"})
    List<Npc> findByCampaignAndVisibilityOrderByNameAsc(Campaign campaign, Visibility visibility);

    @EntityGraph(attributePaths = {"createdBy", "location", "image"})
    Optional<Npc> findByIdAndCampaign(Long id, Campaign campaign);

    /** Locked until the transaction ends, so an edit can't put back a picture replaced at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Npc n where n.id = :id and n.campaign = :campaign")
    Optional<Npc> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);

    Optional<Npc> findByPublicIdAndCampaign(String publicId, Campaign campaign);
}
