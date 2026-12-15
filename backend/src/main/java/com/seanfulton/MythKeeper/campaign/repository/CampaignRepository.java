package com.seanfulton.MythKeeper.campaign.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

public interface CampaignRepository
        extends JpaRepository<Campaign, Long> {

    List<Campaign> findByOwner(User owner);

    /**
     * Bulk delete: the database's ON DELETE CASCADE removes members, invites and
     * characters. An entity-level delete would fail because the memberships loaded for
     * the permission check still reference the campaign in the persistence context.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Campaign c where c.id = :id")
    int deleteCampaignById(@Param("id") Long id);
}
