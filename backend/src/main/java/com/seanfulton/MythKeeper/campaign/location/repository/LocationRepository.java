package com.seanfulton.MythKeeper.campaign.location.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;

public interface LocationRepository extends JpaRepository<Location, Long> {

    /**
     * Every location in the campaign, hidden ones included: the service needs the whole
     * tree to check for cycles and to skip hidden parents. Campaigns hold tens to a few
     * hundred locations, so one query is cheap.
     */
    List<Location> findByCampaignOrderByNameAsc(Campaign campaign);

    Optional<Location> findByIdAndCampaign(Long id, Campaign campaign);

    /** Moves a deleted location's children up to its own parent (null = top level). */
    @Modifying(flushAutomatically = true)
    @Query("update Location l set l.parent = :newParent where l.parent = :oldParent")
    int reparentChildren(@Param("oldParent") Location oldParent, @Param("newParent") Location newParent);

    Optional<Location> findByPublicIdAndCampaign(String publicId, Campaign campaign);
}
