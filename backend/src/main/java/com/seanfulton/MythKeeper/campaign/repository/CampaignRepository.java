package com.seanfulton.MythKeeper.campaign.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.LockModeType;

public interface CampaignRepository
        extends JpaRepository<Campaign, Long> {

    List<Campaign> findByOwner(User owner);

    /** Locked until the transaction ends: its status and owner change one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Campaign c where c.id = :id")
    Optional<Campaign> lockById(@Param("id") Long id);

    Optional<Campaign> findByPublicId(String publicId);

    /**
     * Bulk delete: the database's ON DELETE CASCADE removes members, invites and
     * characters. An entity-level delete would fail because the memberships loaded for
     * the permission check still reference the campaign in the persistence context.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Campaign c where c.id = :id")
    int deleteCampaignById(@Param("id") Long id);
}
